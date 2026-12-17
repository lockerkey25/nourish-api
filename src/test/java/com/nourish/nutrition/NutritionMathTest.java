package com.nourish.nutrition;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Tests for NutritionMath, ported from legacy-python/app/nutrition.py.
 *
 * Where a number looks odd, it was produced by running the Python code, not worked out
 * by hand, so these tests pin down what Python does.
 */
class NutritionMathTest {

    // ---- served ----

    @Test
    void servedMultipliesEveryNutrientByTheServings() {
        // One serving of cheese pieces, from contract/responses/08-meal-1.json.
        // Field order: kcal, protein, fat, cholesterol, iron, calcium, sodium, sugar, vitC, vitD, vitB12
        var twoServings = new ServedItem(1,
                new Nutrients(113, 7.0, 9.3, 27.0, 0.2, 202.0, 174.0, 0.1, 0.0, 0.2, 0.3), 2.0);

        assertThat(NutritionMath.served(twoServings))
                .isEqualTo(new Nutrients(226.0, 14.0, 18.6, 54.0, 0.4, 404.0, 348.0, 0.2, 0.0, 0.4, 0.6));
    }
}
