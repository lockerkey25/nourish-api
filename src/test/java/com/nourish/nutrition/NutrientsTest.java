package com.nourish.nutrition;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NutrientsTest {

    // NutritionMath does its maths on a list of 11 numbers, so toArray() and fromArray()
    // must agree on which number is which. If someone adds a field and forgets one of
    // them, this test fails.
    @Test
    void arrayOrderMatchesTheFieldOrder() {
        var n = new Nutrients(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);

        assertThat(n.toArray()).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
        assertThat(Nutrients.fromArray(n.toArray())).isEqualTo(n);
        assertThat(n.toArray()).hasSize(Nutrients.COUNT);
    }

    @Test
    void zeroIsAllZeros() {
        assertThat(Nutrients.ZERO.toArray()).containsOnly(0.0);
    }
}
