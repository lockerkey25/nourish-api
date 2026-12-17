package com.nourish.history;

import com.nourish.ai.AnalysisUnavailableException;
import com.nourish.ai.HealthAssessment;
import com.nourish.ai.Vision;
import com.nourish.baselines.Baselines;
import com.nourish.baselines.Target;
import com.nourish.nutrition.PythonMath;
import com.nourish.resident.Resident;
import com.nourish.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * A resident's nutrition review. The rules have already worked out the averages and targets
 * (IntakeHistoryService); this writes them up as plain text, hands that to the AI, and returns
 * what it says. The AI describes and explains. It does not decide what is flagged.
 *
 * The three texts are what live Gemini reads, so their wording is copied from main.py exactly.
 */
@Service
public class HealthAssessmentService {

    /** The three texts sent to the AI. */
    public record Prompts(String profile, String nutrients, String signals) {}

    private final IntakeHistoryService historyService;
    private final Vision vision;
    private final Clock clock;

    public HealthAssessmentService(IntakeHistoryService historyService, Vision vision, Clock clock) {
        this.historyService = historyService;
        this.vision = vision;
        this.clock = clock;
    }

    public HealthAssessment assess(Resident resident, int days) {
        Prompts prompts = prompts(resident, historyService.history(resident, days), days, LocalDate.now(clock));
        try {
            return vision.assessHealth(prompts.profile(), prompts.nutrients(), prompts.signals());
        } catch (AnalysisUnavailableException e) {
            throw ApiException.unavailable("assessment unavailable (" + e.getMessage() + ")");
        }
    }

    /** @param days the number the app asked for (not the clamped one), as Python printed it */
    static Prompts prompts(Resident resident, IntakeHistory history, int days, LocalDate today) {
        String conditions = resident.conditions().isEmpty() ? "none recorded" : String.join(", ", resident.conditions());
        String medications = resident.medications().isEmpty() ? "none recorded"
                : String.join(", ", resident.medications().stream().map(m -> m.name() + " " + m.dosePerDay()).toList());
        String profile = "Name: " + resident.name() + "\n"
                + "Sex: " + resident.sex() + "\n"
                + "Age group: " + Baselines.ageGroup(resident.dob(), today) + " (DOB " + resident.dob() + ")\n"
                + "Height: " + resident.heightCm() + " cm\n"
                + "Conditions: " + conditions + "\n"
                + "Medications: " + medications;

        List<String> lines = new ArrayList<>();
        for (String n : history.nutrients()) {
            Double average = history.summary().average().get(n);
            Target target = history.targets().get(n);
            Double lo = target == null ? null : target.min();
            Double hi = target == null ? null : target.max();
            String targetText;
            if (lo != null && hi != null) {
                targetText = PythonMath.roundToInt(lo) + "\u2013" + PythonMath.roundToInt(hi); // an en dash
            } else if (lo != null) {
                targetText = "min " + PythonMath.roundToInt(lo);
            } else if (hi != null) {
                targetText = "max " + PythonMath.roundToInt(hi);
            } else {
                targetText = "no target";
            }
            lines.add("- " + IntakeHistoryService.label(n) + ": avg " + (average == null ? "no data" : average)
                    + " (target " + targetText + ")");
        }
        String nutrients = String.join("\n", lines);

        List<Double> weights = history.weightKg().stream().filter(w -> w != null).toList();
        String weightTrend = "no weight data";
        if (weights.size() >= 2) {
            double first = weights.get(0);
            double last = weights.get(weights.size() - 1);
            double delta = last - first;
            weightTrend = first + " kg \u2192 " + last + " kg (" + (delta >= 0 ? "+" : "")
                    + PythonMath.round(delta, 1) + " kg over period)";
        }
        String signals = "Days fully logged: " + history.summary().daysWithFullLogs() + " of " + days + "\n"
                + "Meals under 25% eaten: " + history.summary().mealsMissed() + "\n"
                + "Weight trend: " + weightTrend;
        return new Prompts(profile, nutrients, signals);
    }
}
