package com.nourish.ai;

import com.nourish.meal.Meal;
import com.nourish.meal.MenuItem;
import com.nourish.nutrition.Nutrients;
import com.nourish.nutrition.NutritionMath;
import com.nourish.nutrition.PythonMath;
import com.nourish.resident.Resident;
import com.nourish.rules.DietRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns the AI's raw answer into a checked, review-ready estimate. Ported from analysis.py.
 *
 * The AI's output is treated as UNTRUSTED. Unknown ids are dropped, values are clamped to 0..100
 * and rounded to a multiple of 5, and anything uncertain is flagged for staff instead of being
 * accepted quietly. Rules decide what is flagged (DietRules); the AI only describes.
 */
public final class AnalysisBuilder {

    private AnalysisBuilder() {}

    /** Nearest multiple of 5, kept between 0 and 100. (Python's round(): an exact half goes to the even number.) */
    static int round5(int value) {
        return Math.max(0, Math.min(100, PythonMath.roundToInt(value / 5.0) * 5));
    }

    public static AnalyzeResponse build(int analysisId, Meal meal, Resident resident, TrayAnalysis raw, String source, String model) {
        Set<Integer> servedIds = new HashSet<>();
        meal.items().forEach(item -> servedIds.add(item.id()));

        // The first estimate for each served food. Estimates for foods that were not served are dropped.
        Map<Integer, ItemEstimate> estimates = new LinkedHashMap<>();
        for (ItemEstimate estimate : raw.items()) {
            if (servedIds.contains(estimate.menuItemId())) {
                estimates.putIfAbsent(estimate.menuItemId(), estimate);
            }
        }

        List<String> reviewReasons = new ArrayList<>();
        if (!raw.sameTray()) {
            reviewReasons.add("Before and after photos may not show the same tray.");
        }
        checkQuality("Before", raw.beforeQuality(), reviewReasons);
        checkQuality("After", raw.afterQuality(), reviewReasons);

        List<AnalyzedItem> items = new ArrayList<>();
        Map<Integer, Integer> percents = new HashMap<>(); // a HashMap allows null values: "not assessed"
        for (MenuItem item : meal.items()) {
            ItemEstimate estimate = estimates.get(item.id());
            Integer percent;
            String observation;
            if (estimate == null) {
                percent = null;
                observation = "";
                reviewReasons.add("No estimate returned for " + item.name() + ".");
            } else if (!estimate.visibleInBefore()) {
                // Not seen on the tray: unknown, not "refused". Staff must decide.
                percent = null;
                observation = item.name() + " was not seen on the tray.";
                reviewReasons.add(item.name() + " is on the menu but wasn't seen in the photo. Set it if it was served.");
            } else {
                percent = round5(estimate.percentEaten());
                observation = estimate.observation();
            }
            percents.put(item.id(), percent);
            items.add(new AnalyzedItem(
                    item.id(), item.name(), item.foodGroup(), percent,
                    estimate == null ? null : estimate.confidence(),
                    observation,
                    percent == null || estimate.confidence() == Confidence.LOW,
                    NutritionMath.served(item.toServedItem()),
                    NutritionMath.consumed(item.toServedItem(), percent)));
        }

        List<ExtraItem> extras = raw.extraItems().stream()
                .map(e -> new ExtraItem(e.name(), e.foodGroup(), round5(e.percentEaten()), e.confidence()))
                .toList();
        if (!extras.isEmpty()) {
            List<String> described = extras.stream().map(e -> e.name() + " (~" + e.percentEaten() + "% eaten)").toList();
            reviewReasons.add("Items not on the menu were seen: " + String.join(", ", described)
                    + ". They aren't counted in the nutrient totals.");
        }

        List<Nutrients> consumed = items.stream().map(AnalyzedItem::consumed).toList();
        List<Nutrients> servedAmounts = items.stream().map(AnalyzedItem::served).toList();
        return new AnalyzeResponse(
                analysisId, meal.id(), resident.id(), source, model,
                NutritionMath.overallPercent(meal.items().stream().map(MenuItem::toServedItem).toList(), percents),
                items,
                NutritionMath.total(consumed),
                NutritionMath.total(servedAmounts),
                DietRules.checkTray(resident.forDietRules(),
                        meal.items().stream().map(MenuItem::forDietRules).toList(),
                        extras.stream().map(ExtraItem::name).toList()),
                reviewReasons, extras, raw.notes());
    }

    // "too_dark" is written "too dark" for staff.
    private static void checkQuality(String label, ImageQuality quality, List<String> reasons) {
        if (quality != ImageQuality.OK) {
            reasons.add(label + " photo quality: " + quality.json().replace('_', ' ').toLowerCase(Locale.ROOT) + ".");
        }
    }
}
