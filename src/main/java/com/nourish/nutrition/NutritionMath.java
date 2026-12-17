package com.nourish.nutrition;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
        for (int i = 0; i < Nutrients.COUNT; i++) {
            // Collect nutrient number i from every part, e.g. all the kcal values.
            double[] column = new double[parts.size()];
            for (int p = 0; p < parts.size(); p++) {
                column[p] = parts.get(p).toArray()[i];
            }
            result[i] = roundToOneDecimal(pythonSum(column));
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
        return new BigDecimal(weighted / servedKcal).setScale(0, RoundingMode.HALF_EVEN).intValue();
    }

    /**
     * Adds numbers exactly the way Python 3.12+ does in sum().
     *
     * Decimals like 0.1 cannot be stored exactly, so every addition drops a tiny error.
     * Python now keeps a running "error so far" and adds it back at the end.
     * This is the Neumaier variant of Kahan summation, copied from CPython's sum().
     *
     * WHEN DOES THIS MATTER? Rarely. total() is only given amounts that served() and
     * consumed() already rounded to 1 decimal, and for those a plain loop gave the same
     * answer as Python in 1,000,000 random trays. The two only disagree when the numbers
     * have 2 or more decimals (see the test). It is kept so that total() gives Python's
     * answer for any input. If it ever feels like too much code, a plain loop would do
     * for today's callers.
     */
    private static double pythonSum(double[] values) {
        double sum = 0.0;
        double error = 0.0; // what the additions lost so far
        for (double x : values) {
            double t = sum + x;
            if (Math.abs(sum) >= Math.abs(x)) {
                error += (sum - t) + x; // x was the smaller one; its low digits may be lost
            } else {
                error += (x - t) + sum; // sum was the smaller one
            }
            sum = t;
        }
        // Add the lost amount back (unless it is zero or not a real number)
        if (error != 0 && Double.isFinite(error)) {
            sum += error;
        }
        return sum;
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
