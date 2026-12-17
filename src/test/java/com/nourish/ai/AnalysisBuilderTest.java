package com.nourish.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.nourish.contract.ApiTest;
import com.nourish.contract.Contract;
import com.nourish.meal.MealRepository;
import com.nourish.resident.ResidentRepository;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The mock AI always gives one tidy answer, but a real one will not. These tests feed the awkward
 * answers through AnalysisBuilder: foods the AI did not see or skipped, percents out of range or
 * not a multiple of 5, unknown or repeated ids, blurry photos, and extra foods that trigger an alert.
 *
 * The expected answers come from running Python's analysis.build_response on the same input
 * (contract/dump_analysis_cases.py), so they show what the app used to do.
 */
class AnalysisBuilderTest extends ApiTest {

    private static final Path DIR = Path.of("src/test/resources/analysis");

    @Autowired
    MealRepository meals;

    @Autowired
    ResidentRepository residents;

    @Autowired
    JsonMapper json;

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"mixed-meal-1", "blurry-extra-allergen", "plain-meal-6"})
    void buildsTheSameAnswerAsPython(String scenario) throws Exception {
        JsonNode input = json.readTree(DIR.resolve(scenario + ".raw.json").toFile());
        TrayAnalysis raw = json.treeToValue(input.get("answer"), TrayAnalysis.class);
        var meal = meals.find(input.get("meal_id").asInt()).orElseThrow();
        var resident = residents.find(meal.residentId()).orElseThrow();
        JsonNode expected = json.readTree(DIR.resolve(scenario + ".expected.json").toFile());

        var built = AnalysisBuilder.build(1, meal, resident, raw, "gemini", "gemini-test");

        var problems = Contract.differences(new Contract.Recorded(scenario, 200, expected), 200, json.writeValueAsString(built));
        assertThat(problems).isEmpty();
    }

    // The percent is rounded to a multiple of 5 and kept between 0 and 100.
    @Test
    void roundsToTheNearestFiveAndClamps() {
        assertThat(AnalysisBuilder.round5(87)).isEqualTo(85);
        assertThat(AnalysisBuilder.round5(88)).isEqualTo(90);
        assertThat(AnalysisBuilder.round5(-3)).isEqualTo(0);
        assertThat(AnalysisBuilder.round5(102)).isEqualTo(100);
        assertThat(AnalysisBuilder.round5(0)).isEqualTo(0);
    }
}
