package com.nourish.baselines;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests for Baselines, ported from legacy-python/app/baselines.py.
 *
 * "Today" is always passed in. The contract was recorded on 2026-12-11, and a test that
 * used the real date would give different answers as time passes.
 * Expected values come from running the Python code.
 */
class BaselinesTest {

    // The day the contract responses were recorded.
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    // ---- age ----

    @Test
    void ageCountsBirthdaysThatHaveHappened() {
        assertThat(Baselines.ageYears(LocalDate.of(1948, 3, 14), TODAY)).isEqualTo(78);   // birthday was in March
        assertThat(Baselines.ageYears(LocalDate.of(1948, 12, 11), TODAY)).isEqualTo(78);  // birthday is today
        assertThat(Baselines.ageYears(LocalDate.of(1948, 12, 12), TODAY)).isEqualTo(77);  // birthday is tomorrow
    }

    @Test
    void ageOfSomeoneBornOnLeapDay() {
        var dob = LocalDate.of(2000, 2, 29);

        assertThat(Baselines.ageYears(dob, LocalDate.of(2001, 2, 28))).isEqualTo(0); // not yet 1
        assertThat(Baselines.ageYears(dob, LocalDate.of(2001, 3, 1))).isEqualTo(1);
        assertThat(Baselines.ageYears(dob, LocalDate.of(2004, 2, 29))).isEqualTo(4);
    }

    // ---- conditions ----

    // Conditions are free text typed by staff, like "Type 2 Diabetes", so the check
    // looks for a keyword inside the text, ignoring upper and lower case.
    @Test
    void hasConditionFindsAKeywordIgnoringCase() {
        var conditions = List.of("Type 2 Diabetes", "Hypertension");

        assertThat(Baselines.hasCondition(conditions, "diabet")).isTrue();
        assertThat(Baselines.hasCondition(conditions, "kidney", "ckd")).isFalse();
        assertThat(Baselines.hasCondition(conditions, "kidney", "hypertension")).isTrue(); // any one keyword is enough
    }

    @Test
    void hasConditionIsFalseWithNoConditions() {
        assertThat(Baselines.hasCondition(List.of(), "kidney")).isFalse();
    }

    // The keyword can match inside a longer word, so "ckd" is found in "backdrop".
    // That is how Python behaves. Copied for now; fix it in its own change if it matters.
    @Test
    void hasConditionMatchesInsideLongerWords() {
        assertThat(Baselines.hasCondition(List.of("backdrop"), "ckd")).isTrue();
    }

    // ---- age group ----

    @Test
    void ageGroupSplitsAtSeventy() {
        assertThat(Baselines.ageGroup(LocalDate.of(1956, 12, 11), TODAY)).isEqualTo("51-70"); // 70 today
        assertThat(Baselines.ageGroup(LocalDate.of(1955, 12, 12), TODAY)).isEqualTo("51-70"); // 70, turns 71 tomorrow
        assertThat(Baselines.ageGroup(LocalDate.of(1955, 12, 11), TODAY)).isEqualTo("71+");   // 71 today
    }

    // Python has no lower limit, so anyone 70 or under is "51-70", even a 36-year-old.
    // The residents are all older than 51, so it never comes up; this keeps the port faithful.
    @Test
    void ageGroupHasNoLowerLimit() {
        assertThat(Baselines.ageGroup(LocalDate.of(1990, 1, 1), TODAY)).isEqualTo("51-70");
    }
}
