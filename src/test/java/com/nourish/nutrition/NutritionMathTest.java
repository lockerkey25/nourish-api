package com.nourish.nutrition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    private static final ServedItem STRAWBERRIES = new ServedItem(6,
            new Nutrients(24, 0.5, 0.2, 0.0, 0.3, 9.0, 1.0, 4.9, 42.0, 0.0, 0.0), 1.0);
    private static final ServedItem TOAST = new ServedItem(10,
            new Nutrients(128, 5.0, 2.0, 0.0, 1.5, 30.0, 159.0, 1.5, 0.0, 0.0, 0.0), 1.0);
    private static final ServedItem OMELETTE = new ServedItem(5,
            new Nutrients(154, 11.0, 11.5, 380.0, 1.3, 50.0, 200.0, 1.0, 0.0, 2.2, 1.1), 1.0);
    private static final List<ServedItem> MEAL_1 = List.of(CHEESE, STRAWBERRIES, TOAST, OMELETTE);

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

    // ---- total ----

    @Test
    void totalAddsEachNutrientAcrossTheTray() {
        var served = MEAL_1.stream().map(NutritionMath::served).toList();

        // Worked out by running the Python code on the same four foods
        assertThat(NutritionMath.total(served))
                .isEqualTo(new Nutrients(419.0, 23.5, 23.0, 407.0, 3.3, 291.0, 534.0, 7.5, 42.0, 2.4, 1.4));
    }

    @Test
    void totalOfNothingIsZero() {
        assertThat(NutritionMath.total(List.of())).isEqualTo(Nutrients.ZERO);
    }

    // Since Python 3.12, sum() adds floats with error compensation. A plain Java loop
    // gets 180.0 here, and Python gets 179.9, because the true total is 179.95 and the
    // two ways of adding land on different sides of it.
    // These values have 2 decimals, which served() and consumed() never produce, so this
    // does not happen with real trays. The test pins the behaviour for any input.
    @Test
    void totalAddsFloatsTheWayPythonSumDoes() {
        var parts = List.of(23.04, 41.4, 43.49, 39.0, 31.15, 1.87).stream()
                .map(kcal -> new Nutrients(kcal, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0))
                .toList();

        assertThat(NutritionMath.total(parts).kcal()).isEqualTo(179.9);
    }

    // ---- overallPercent ----

    // The real confirmation recorded in contract/responses/34-confirm.json:
    // 100%, 50%, 25%, 0% of meal 1's four foods gave an overall of 37.
    @Test
    void overallPercentMatchesTheRecordedConfirmation() {
        var percents = Map.of(7, 100, 6, 50, 10, 25, 5, 0);

        assertThat(NutritionMath.overallPercent(MEAL_1, percents)).isEqualTo(37);
    }

    // Python's round() of an exact half goes to the even number: 36.5 -> 36, but 37.5 -> 38.
    @Test
    void overallPercentRoundsHalvesToEven() {
        var items = List.of(kcalOnly(1, 100, 1.0), kcalOnly(2, 100, 1.0));

        assertThat(NutritionMath.overallPercent(items, Map.of(1, 36, 2, 37))).isEqualTo(36);
        assertThat(NutritionMath.overallPercent(items, Map.of(1, 37, 2, 38))).isEqualTo(38);
    }

    @Test
    void overallPercentIgnoresFoodsThatWereNotAssessed() {
        var items = List.of(kcalOnly(1, 100, 1.0), kcalOnly(2, 300, 1.0));
        var percents = new HashMap<Integer, Integer>();
        percents.put(1, 100);
        percents.put(2, null); // the AI skipped this one

        // Only the 100 kcal food counts, so it is 100%, not 25%.
        assertThat(NutritionMath.overallPercent(items, percents)).isEqualTo(100);
    }

    @Test
    void overallPercentIsNullWhenNothingCanBeWorkedOut() {
        var items = List.of(kcalOnly(1, 100, 1.0));
        var notAssessed = new HashMap<Integer, Integer>();
        notAssessed.put(1, null);

        assertThat(NutritionMath.overallPercent(items, notAssessed)).isNull();          // percent is null
        assertThat(NutritionMath.overallPercent(items, Map.of())).isNull();             // no entry at all
        assertThat(NutritionMath.overallPercent(List.of(kcalOnly(1, 0, 1.0)), Map.of(1, 50))).isNull(); // 0 kcal served
    }
}
