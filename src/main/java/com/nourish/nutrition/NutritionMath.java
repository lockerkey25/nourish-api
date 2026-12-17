package com.nourish.nutrition;

import java.util.List;
import java.util.Map;

/**
 * Nutrient maths, ported from legacy-python/app/nutrition.py.
 *
 * "Deterministic" means the same input always gives the same answer. There is no AI here:
 *     served   = nutrients in one serving x number of servings
 *     consumed = served x percent eaten
 * plus totals over a tray, and the calorie-weighted percent eaten.
 *
 * Like DietRules, this has no Spring and no database. Numbers go in, numbers come out.
 */
public final class NutritionMath {

    private NutritionMath() {} // only static methods, so nobody needs to create one

    /** The nutrients on the tray for this food: per-serving values x servings. Each rounded to 1 decimal. */
    public static Nutrients served(ServedItem item) {
        double[] perServing = item.perServing().toArray();
        double[] result = new double[Nutrients.COUNT];
        for (int i = 0; i < Nutrients.COUNT; i++) {
            result[i] = PythonMath.round(perServing[i] * item.servings(), 1);
        }
        return Nutrients.fromArray(result);
    }

    /**
     * What the resident actually ate: per-serving values x servings x percent eaten.
     *
     * percentEaten is Integer (a capital I), not int, so it can be null.
     * null means "nobody assessed this food", which is not the same as 0 ("ate none of it").
     * An unassessed food counts as nothing eaten, so the answer is all zeros.
     */
    public static Nutrients consumed(ServedItem item, Integer percentEaten) {
        if (percentEaten == null) {
            return Nutrients.ZERO;
        }
        // Same order of operations as Python: (servings x percent) / 100.
        // A different order can change the last digit of a decimal number.
        double share = item.servings() * percentEaten / 100;
        double[] perServing = item.perServing().toArray();
        double[] result = new double[Nutrients.COUNT];
        for (int i = 0; i < Nutrients.COUNT; i++) {
            result[i] = PythonMath.round(perServing[i] * share, 1);
        }
        return Nutrients.fromArray(result);
    }

    /** Adds up a list of nutrient amounts, one nutrient at a time. Each total is rounded to 1 decimal. */
    public static Nutrients total(List<Nutrients> parts) {
        double[] result = new double[Nutrients.COUNT];
        for (int i = 0; i < Nutrients.COUNT; i++) {
            // Collect nutrient number i from every part, e.g. all the kcal values.
            double[] column = new double[parts.size()];
            for (int p = 0; p < parts.size(); p++) {
                column[p] = parts.get(p).toArray()[i];
            }
            result[i] = PythonMath.round(PythonMath.sum(column), 1);
        }
        return Nutrients.fromArray(result);
    }

    /**
     * Calorie-weighted percent eaten across the tray, or null if it cannot be worked out.
     *
     * Weighting by calories means leaving the broccoli counts for less than leaving the
     * salmon, which is closer to what matters clinically than a simple average.
     *
     * Example: 100 kcal fully eaten and 300 kcal not eaten at all is 25%, not 50%.
     *
     * @param percents food id -> percent eaten. A missing id or a null value both mean
     *                 "not assessed", and that food is left out of the calculation.
     * @return a whole number 0-100, or null when no assessed food had any calories
     */
    public static Integer overallPercent(List<ServedItem> items, Map<Integer, Integer> percents) {
        double weighted = 0.0;   // calories eaten, scaled by 100 (kcal x percent)
        double servedKcal = 0.0; // calories on the tray, counting only assessed foods
        for (ServedItem item : items) {
            Integer percent = percents.get(item.id());
            if (percent == null) {
                continue; // skip to the next food
            }
            double kcal = item.perServing().kcal() * item.servings();
            weighted += kcal * percent;
            servedKcal += kcal;
        }
        if (servedKcal == 0) {
            return null;
        }
        // Same idea as roundToOneDecimal: an exact half goes to the even whole number.
        return PythonMath.roundToInt(weighted / servedKcal);
    }
}
