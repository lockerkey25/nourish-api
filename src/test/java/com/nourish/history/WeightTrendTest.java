package com.nourish.history;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Weights are one entry per day, oldest first, with null for a day nobody was weighed. */
class WeightTrendTest {

    @Test
    void losingFivePercentIsSignificant() {
        assertThat(WeightTrend.significantLoss(Arrays.asList(80.0, null, 76.0))).isTrue();
    }

    @Test
    void losingLessIsNot() {
        assertThat(WeightTrend.significantLoss(Arrays.asList(80.0, 76.1))).isFalse();
    }

    @Test
    void gainingIsNot() {
        assertThat(WeightTrend.significantLoss(Arrays.asList(76.0, 80.0))).isFalse();
    }

    @Test
    void oneWeighingOrNoneSaysNothing() {
        assertThat(WeightTrend.significantLoss(Arrays.asList(null, 70.0, null))).isFalse();
        assertThat(WeightTrend.significantLoss(List.of())).isFalse();
    }

    @Test
    void onlyTheLastThirtyDaysCount() {
        List<Double> weights = new ArrayList<>(Collections.nCopies(31, null));
        weights.set(0, 90.0);  // 31 days ago: too old
        weights.set(1, 80.0);
        weights.set(30, 78.0); // 2.5% below 80
        assertThat(WeightTrend.significantLoss(weights)).isFalse();
    }
}
