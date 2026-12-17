package com.nourish.nutrition;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Nutrient maths, ported from legacy-python/app/nutrition.py.
 *
 * "Deterministic" means the same input always gives the same answer. There is no AI here:
 *     served   = nutrients in one serving x number of servings
 *     consumed = served x percent eaten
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
            result[i] = roundToOneDecimal(perServing[i] * share);
        }
        return Nutrients.fromArray(result);
    }

    /** Adds up a list of nutrient amounts, one nutrient at a time. Each total is rounded to 1 decimal. */
    public static Nutrients total(List<Nutrients> parts) {
        double[] result = new double[Nutrients.COUNT];
        for (Nutrients part : parts) {
            double[] values = part.toArray();
            for (int i = 0; i < Nutrients.COUNT; i++) {
                result[i] += values[i];
            }
        }
        for (int i = 0; i < Nutrients.COUNT; i++) {
            result[i] = roundToOneDecimal(result[i]);
        }
        return Nutrients.fromArray(result);
    }

    /**
     * Rounds like Python's round(x, 1): to one decimal place, with an exact half going to
     * the even digit. Java's Math.round would turn 0.25 into 0.3; Python gives 0.2.
     *
     * "new BigDecimal(double)" uses the number exactly as the computer stores it. That is
     * the same thing Python looks at, so the two agree even for numbers like 0.35 that
     * are stored slightly below what they look like.
     */
    private static double roundToOneDecimal(double value) {
        return new BigDecimal(value).setScale(1, RoundingMode.HALF_EVEN).doubleValue();
    }
}
