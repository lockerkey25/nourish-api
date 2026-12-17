package com.nourish.nutrition;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Two small pieces of arithmetic where Java and Python give different answers.
 * The phone app expects the numbers Python produced, so Java copies Python here.
 */
public final class PythonMath {

    private PythonMath() {} // only static methods, so nobody needs to create one

    /**
     * Rounds like Python's round(x, digits): to that many decimals, with an exact half going
     * to the even digit. Java's Math.round would turn 0.25 into 0.3; Python gives 0.2.
     *
     * "new BigDecimal(double)" uses the number exactly as the computer stores it. That is
     * the same thing Python looks at, so the two agree even for numbers like 0.35 that
     * are stored slightly below what they look like.
     */
    public static double round(double value, int digits) {
        return new BigDecimal(value).setScale(digits, RoundingMode.HALF_EVEN).doubleValue();
    }

    /** Rounds like Python's round(x) with no digits: a whole number, an exact half going to the even one. */
    public static int roundToInt(double value) {
        return new BigDecimal(value).setScale(0, RoundingMode.HALF_EVEN).intValue();
    }

    /**
     * Adds numbers exactly the way Python 3.12+ does in sum().
     *
     * Decimals like 0.1 cannot be stored exactly, so every addition drops a tiny error.
     * Python now keeps a running "error so far" and adds it back at the end.
     * This is the Neumaier variant of Kahan summation, copied from CPython's sum().
     *
     * WHEN DOES THIS MATTER? Only when the numbers have 2 or more decimals, and a plain loop
     * would give a different last digit. Values rounded to 1 decimal never hit it. The
     * vitamin averages in the 30-day history have 2 decimals, so it can matter there.
     */
    public static double sum(double[] values) {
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
}
