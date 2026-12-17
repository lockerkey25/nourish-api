package com.nourish.meal;

import com.nourish.ai.AnalysisRepository;
import com.nourish.nutrition.Nutrients;
import com.nourish.nutrition.NutritionMath;
import com.nourish.nutrition.ServedItem;
import com.nourish.web.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirms a meal: staff say how much of each food was eaten.
 * Only confirmed intake counts toward a resident's record. The AI's estimate is kept for audit
 * but never feeds the totals.
 *
 * A SERVICE holds the steps of one action. The controller handles HTTP; the repositories handle
 * SQL; this class decides what happens in between.
 */
@Service
public class ConfirmService {

    private final MealRepository meals;
    private final AnalysisRepository analyses;

    public ConfirmService(MealRepository meals, AnalysisRepository analyses) {
        this.meals = meals;
        this.analyses = analyses;
    }

    // @Transactional: everything below is saved together or not at all.
    @Transactional
    public ConfirmResponse confirm(int mealId, ConfirmRequest request) {
        Meal meal = meals.find(mealId).orElseThrow(() -> ApiException.notFound("meal not found"));

        Map<Integer, MenuItem> served = new LinkedHashMap<>();
        meal.items().forEach(item -> served.put(item.id(), item));

        // Percent per food, in the order given. A food listed twice keeps its first position and its last value.
        Map<Integer, Integer> given = new LinkedHashMap<>();
        request.items().forEach(item -> given.put(item.menuItemId(), item.percentEaten()));
        if (!Set.copyOf(given.keySet()).equals(served.keySet())) {
            throw ApiException.unprocessable("provide percent_eaten for exactly the served items");
        }

        Map<Integer, Integer> aiPercents = aiPercentsFor(mealId, request.analysisId());

        meals.replaceIntake(mealId, given, aiPercents, request.analysisId());
        meals.markConfirmed(mealId);

        List<ServedItem> trayItems = meal.items().stream().map(MenuItem::toServedItem).toList();
        Integer overall = NutritionMath.overallPercent(trayItems, given);

        List<Nutrients> consumed = new ArrayList<>();
        given.forEach((id, percent) -> consumed.add(NutritionMath.consumed(served.get(id).toServedItem(), percent)));

        List<Integer> adjusted = new ArrayList<>();
        given.forEach((id, percent) -> {
            if (aiPercents.containsKey(id) && !aiPercents.get(id).equals(percent)) {
                adjusted.add(id);
            }
        });
        // "overall or 0" in Python: nothing assessed counts as 0.
        return new ConfirmResponse(mealId, overall == null ? 0 : overall, NutritionMath.total(consumed), adjusted);
    }

    // The AI's percent for each food that was really on the tray. Empty without an analysis.
    private Map<Integer, Integer> aiPercentsFor(int mealId, Integer analysisId) {
        Map<Integer, Integer> percents = new LinkedHashMap<>();
        if (analysisId == null) {
            return percents;
        }
        if (!analyses.existsForMeal(analysisId, mealId)) {
            throw ApiException.notFound("analysis not found for this meal");
        }
        analyses.find(analysisId, mealId).ifPresent(raw -> raw.items().stream()
                .filter(estimate -> estimate.visibleInBefore())
                .forEach(estimate -> percents.put(estimate.menuItemId(), estimate.percentEaten())));
        return percents;
    }
}
