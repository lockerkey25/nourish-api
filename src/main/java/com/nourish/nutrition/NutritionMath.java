package com.nourish.nutrition;

/**
 * Nutrient maths, ported from legacy-python/app/nutrition.py.
 *
 * "Deterministic" means the same input always gives the same answer. There is no AI here:
 *     served = nutrients in one serving x number of servings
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
            result[i] = roundToOneDecimal(perServing[i] * item.servings());
        }
        return Nutrients.fromArray(result);
    }

    private static double roundToOneDecimal(double value) {
        // x10, round to a whole number, then /10. This is the usual Java way.
        return Math.round(value * 10) / 10.0;
    }
}
