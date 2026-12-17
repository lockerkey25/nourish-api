package com.nourish.baselines;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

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

    // ---- targets: the defaults, for a resident with no conditions and no diet flags ----

    private static ResidentProfile healthy(String sex, LocalDate dob) {
        return new ResidentProfile(sex, dob, List.of(), List.of());
    }

    /** A target with a minimum only, or a maximum only, or both. null means "no limit". */
    private static Target range(Double min, Double max) {
        return new Target(min, max);
    }

    @Test
    void defaultTargetsForAWomanUnderSeventyOne() {
        var targets = Baselines.targets(healthy("female", LocalDate.of(1960, 6, 1)), 60.0, TODAY);

        assertThat(targets).containsOnly(
                entry("kcal", range(1600.0, null)),
                entry("protein_g", range(60.0, null)),        // 1 g per kg of body weight
                entry("calcium_mg", range(1200.0, 2000.0)),   // women need 1200
                entry("vitamin_d_mcg", range(15.0, 100.0)),   // 15 until 71
                entry("vitamin_b12_mcg", range(2.4, null)),
                entry("iron_mg", range(8.0, 45.0)),
                entry("vitamin_c_mg", range(75.0, 2000.0)),   // 75 for women
                entry("sodium_mg", range(null, 2300.0)),
                entry("cholesterol_mg", range(null, 300.0)),
                entry("sugar_g", range(null, 50.0)));
    }

    @Test
    void defaultTargetsForAManOverSeventy() {
        var targets = Baselines.targets(healthy("male", LocalDate.of(1940, 1, 1)), 80.0, TODAY);

        assertThat(targets).containsOnly(
                entry("kcal", range(2000.0, null)),
                entry("protein_g", range(80.0, null)),
                entry("calcium_mg", range(1200.0, 2000.0)),   // men need 1200 from 71
                entry("vitamin_d_mcg", range(20.0, 100.0)),   // 20 from 71
                entry("vitamin_b12_mcg", range(2.4, null)),
                entry("iron_mg", range(8.0, 45.0)),
                entry("vitamin_c_mg", range(90.0, 2000.0)),   // 90 for men
                entry("sodium_mg", range(null, 2300.0)),
                entry("cholesterol_mg", range(null, 300.0)),
                entry("sugar_g", range(null, 50.0)));
    }

    @Test
    void aManUnderSeventyOneNeedsLessCalcium() {
        var targets = Baselines.targets(healthy("male", LocalDate.of(1960, 6, 1)), 80.0, TODAY);

        assertThat(targets.get("calcium_mg")).isEqualTo(range(1000.0, 2000.0));
    }

    // With no weight on record the protein target assumes 65 kg. Python uses "weight or 65",
    // so a weight of 0 also counts as missing.
    @Test
    void proteinAssumes65KgWhenThereIsNoWeight() {
        var man = healthy("male", LocalDate.of(1960, 6, 1));

        assertThat(Baselines.targets(man, null, TODAY).get("protein_g")).isEqualTo(range(65.0, null));
        assertThat(Baselines.targets(man, 0.0, TODAY).get("protein_g")).isEqualTo(range(65.0, null));
    }

    // ---- targets: the sodium limit drops from 2300 to 1500 ----

    private static Target sodiumFor(List<String> conditions, List<String> dietFlags) {
        var resident = new ResidentProfile("male", LocalDate.of(1948, 3, 14), conditions, dietFlags);
        return Baselines.targets(resident, 80.0, TODAY).get("sodium_mg");
    }

    @Test
    void lowSodiumFlagLowersTheSodiumLimit() {
        assertThat(sodiumFor(List.of(), List.of("low_sodium"))).isEqualTo(range(null, 1500.0));
    }

    @Test
    void hypertensionLowersTheSodiumLimit() {
        assertThat(sodiumFor(List.of("Hypertension"), List.of())).isEqualTo(range(null, 1500.0));
    }

    @Test
    void heartFailureLowersTheSodiumLimit() {
        assertThat(sodiumFor(List.of("Congestive heart failure"), List.of())).isEqualTo(range(null, 1500.0));
    }

    @Test
    void otherConditionsLeaveTheSodiumLimitAlone() {
        assertThat(sodiumFor(List.of("osteoporosis"), List.of("pureed"))).isEqualTo(range(null, 2300.0));
    }

    // ---- targets: kidney disease reverses the protein advice ----

    private static Target proteinFor(List<String> conditions, Double weightKg) {
        var resident = new ResidentProfile("male", LocalDate.of(1944, 11, 5), conditions, List.of());
        return Baselines.targets(resident, weightKg, TODAY).get("protein_g");
    }

    // Normally protein has a minimum. With kidney disease it gets a minimum AND a maximum:
    // 0.6 to 0.8 g per kg, because too much protein strains weak kidneys.
    //
    // 54.32000000000001 is not a typo. 67.9 x 0.8 is not exact in binary, and Python prints the
    // same long number in contract/responses/18-intake-history-resident-3.json. It must NOT be
    // rounded, or it would no longer match.
    @Test
    void kidneyDiseaseGivesAProteinRangeInsteadOfAMinimum() {
        var conditions = List.of("dysphagia", "chronic kidney disease stage 3"); // resident 3 in the contract

        assertThat(proteinFor(conditions, 67.9)).isEqualTo(range(40.74, 54.32000000000001));
    }

    @Test
    void ckdAbbreviationCountsAsKidneyDisease() {
        assertThat(proteinFor(List.of("CKD stage 4"), 80.0)).isEqualTo(range(48.0, 64.0));
    }

    @Test
    void kidneyProteinRangeAlsoAssumes65KgWithNoWeight() {
        assertThat(proteinFor(List.of("kidney disease"), null)).isEqualTo(range(39.0, 52.0));
    }

    @Test
    void otherConditionsKeepTheProteinMinimum() {
        assertThat(proteinFor(List.of("diabetes"), 80.0)).isEqualTo(range(80.0, null));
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
