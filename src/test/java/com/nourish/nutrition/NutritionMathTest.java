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

    // Cheese pieces, copied from contract/responses/08-meal-1.json (1 serving).
    // Field order: kcal, protein, fat, cholesterol, iron, calcium, sodium, sugar, vitC, vitD, vitB12
    private static final ServedItem CHEESE = new ServedItem(7,
            new Nutrients(113, 7.0, 9.3, 27.0, 0.2, 202.0, 174.0, 0.1, 0.0, 0.2, 0.3), 1.0);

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

    /** A food whose only nutrient is calories. */
    private static ServedItem kcalOnly(int id, double kcal, double servings) {
        return new ServedItem(id, new Nutrients(kcal, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), servings);
    }

    // Python's round(x, 1) sends an exact half to the EVEN digit; Java's Math.round goes up.
    // 0.25 is stored exactly, so it is a true tie: Python gives 0.2 (Math.round would give 0.3).
    // 0.35 is stored as 0.34999999999999997..., just under a half, so both languages give 0.3.
    // 0.75 is a tie again, and the even neighbour is 0.8.
    @Test
    void servedRoundsToOneDecimalLikePython() {
        assertThat(NutritionMath.served(kcalOnly(1, 0.25, 1.0)).kcal()).isEqualTo(0.2);
        assertThat(NutritionMath.served(kcalOnly(1, 0.35, 1.0)).kcal()).isEqualTo(0.3);
        assertThat(NutritionMath.served(kcalOnly(1, 0.75, 1.0)).kcal()).isEqualTo(0.8);
    }

    // ---- consumed ----

    @Test
    void consumedIsServedTimesPercentEaten() {
        // 2 servings of 113 kcal, half eaten = 113
        assertThat(NutritionMath.consumed(kcalOnly(1, 113, 2.0), 50).kcal()).isEqualTo(113.0);
        // 1.5 servings of 100 kcal, 33% eaten = 49.5
        assertThat(NutritionMath.consumed(kcalOnly(1, 100, 1.5), 33).kcal()).isEqualTo(49.5);
    }

    @Test
    void consumedIsZeroWhenThereIsNoPercent() {
        // null means "not assessed", which is different from 0% (ate none of it)
        assertThat(NutritionMath.consumed(CHEESE, null)).isEqualTo(Nutrients.ZERO);
    }

    @Test
    void consumedAtZeroPercentIsZero() {
        assertThat(NutritionMath.consumed(CHEESE, 0)).isEqualTo(Nutrients.ZERO);
    }
}
