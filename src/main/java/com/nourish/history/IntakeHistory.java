package com.nourish.history;

import com.nourish.baselines.Target;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Daily nutrient totals for the app's long-term chart. Staff-confirmed intake only.
 *
 * Most lists have one entry per day, oldest first, in step with {@code dates}. A day that was
 * not fully logged has null for its nutrient totals: a gap, not "ate nothing".
 *
 * @param nutrients    the nutrient names, in chart order
 * @param food         per nutrient, the daily totals from meals only
 * @param total        per nutrient, the daily totals from meals plus supplements
 * @param targets      per nutrient, the daily min and max (there is none for fat_g)
 * @param weightKg     the weight logged each day, or null
 * @param mealsLogged  how many meals were confirmed each day
 * @param mealsMissed  how many confirmed meals were under 25% eaten each day
 */
public record IntakeHistory(
        int residentId,
        List<LocalDate> dates,
        List<String> nutrients,
        Map<String, List<Double>> food,
        Map<String, List<Double>> total,
        Map<String, Target> targets,
        List<Double> weightKg,
        List<Integer> mealsLogged,
        List<Integer> mealsMissed,
        Summary summary) {

    /**
     * @param daysWithFullLogs days when all 3 meals were confirmed
     * @param average          per nutrient, the average of the full days (null if there are none)
     * @param severeAlerts     for example "Calories low": an average more than 25% under the minimum, or 20% over the maximum
     * @param warningAlerts    an average 10% under the minimum, or over the maximum
     */
    public record Summary(
            int daysWithFullLogs,
            int mealsMissed,
            Map<String, Double> average,
            List<String> severeAlerts,
            List<String> warningAlerts) {}
}
