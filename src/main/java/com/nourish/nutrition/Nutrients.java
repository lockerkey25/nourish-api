package com.nourish.nutrition;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * An amount of each nutrient we track. Ported from the Nutrients model in schemas.py.
 *
 * It is used for three different things, so read the name of the variable to know which:
 *   - the values in ONE serving of a food
 *   - the amount SERVED (serving values x number of servings)
 *   - the amount CONSUMED (served x percent eaten)
 *
 * The units are in the names: g = grams, mg = milligrams, mcg = micrograms.
 * "double" is Java's type for a number with a decimal point (like Python's float).
 *
 * JSON NAMES: Jackson's snake_case setting turns vitaminCMg into "vitamin_cmg" (it does not split
 * two capital letters in a row). The app expects "vitamin_c_mg", so those two carry an explicit name.
 *
 * The order of the fields matters. toArray() and fromArray() below must list them
 * in exactly this order, and a test checks that they do.
 */
public record Nutrients(
        double kcal,
        double proteinG,
        double fatG,
        double cholesterolMg,
        double ironMg,
        double calciumMg,
        double sodiumMg,
        double sugarG,
        @JsonProperty("vitamin_c_mg") double vitaminCMg,
        @JsonProperty("vitamin_d_mcg") double vitaminDMcg,
        double vitaminB12Mcg) {

    // A constant: one shared object that is all zeros. Python's Nutrients() with no
    // arguments does the same, because every field defaults to 0.
    // "static" = belongs to the class itself, not to one Nutrients object.
    // "final"  = can never be pointed at a different object.
    public static final Nutrients ZERO = new Nutrients(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    // How many nutrients there are. NutritionMath uses it to loop over every one.
    static final int COUNT = 11;

    // No "public" on the two methods below, so only classes in this same package
    // (com.nourish.nutrition) can use them. That is called "package-private".
    // They exist so NutritionMath can do the same maths on all 11 fields with one loop,
    // instead of copying the same line 11 times.

    /** The 11 values as a plain list of numbers (an array), in the field order above. */
    double[] toArray() {
        return new double[] {
                kcal, proteinG, fatG, cholesterolMg, ironMg, calciumMg,
                sodiumMg, sugarG, vitaminCMg, vitaminDMcg, vitaminB12Mcg };
    }

    /** The reverse of toArray(): build a Nutrients from 11 numbers in the same order. */
    static Nutrients fromArray(double[] v) {
        return new Nutrients(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10]);
    }
}
