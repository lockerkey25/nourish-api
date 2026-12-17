package com.nourish.meal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nourish.ai.AnalysisRepository;
import com.nourish.ai.Confidence;
import com.nourish.ai.ImageQuality;
import com.nourish.ai.ItemEstimate;
import com.nourish.ai.TrayAnalysis;
import com.nourish.contract.ApiTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Staff confirming how much was eaten. Only confirmed intake counts toward a resident's record. */
class ConfirmRoutesTest extends ApiTest {

    @Autowired
    AnalysisRepository analyses;

    private static MockHttpServletRequestBuilder confirm(int mealId, String body) {
        return post("/api/meals/" + mealId + "/confirm").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /** An AI answer for meal 1 with the same percentages the mock gives: 7 -> 80, 6 -> 80, 10 -> 25, 5 -> 50. */
    private int saveAnalysisForMeal1() {
        var estimates = List.of(estimate(7, 80), estimate(6, 80), estimate(10, 25), estimate(5, 50));
        return analyses.save(1, "mock", "mock",
                new TrayAnalysis("(mock)", true, ImageQuality.OK, ImageQuality.OK, estimates, List.of(), "notes"));
    }

    private static ItemEstimate estimate(int menuItemId, int percent) {
        return new ItemEstimate(menuItemId, true, "before", "after", percent, Confidence.HIGH, "observation");
    }

    // Staff say 100, 50, 25 and 0 percent. The AI said 80, 80, 25 and 50, so three were adjusted (not item 10).
    @Test
    @Transactional
    void confirmingAMealRecordsTheIntakeAndMarksItConfirmed() throws Exception {
        int analysisId = saveAnalysisForMeal1();
        String body = """
                {"analysis_id": %d, "items": [
                  {"menu_item_id": 7, "percent_eaten": 100}, {"menu_item_id": 6, "percent_eaten": 50},
                  {"menu_item_id": 10, "percent_eaten": 25}, {"menu_item_id": 5, "percent_eaten": 0}]}
                """.formatted(analysisId);

        check(34, confirm(1, body));                     // 34-confirm.json
        check(35, get("/api/meals/1"));                  // 35-meal-1-after-confirm.json: status is now "confirmed"
        check(37, get("/api/meals/unlogged?meal_type=breakfast")); // 37-unlogged-breakfast-after.json: meal 1 is gone
    }

    @Test
    @Transactional
    void everyServedItemMustBeGiven() throws Exception {
        check(27, confirm(1, "{\"items\":[{\"menu_item_id\":1,\"percent_eaten\":50}]}")); // 27-err-confirm-wrong-items.json
    }

    @Test
    @Transactional
    void aPercentOver100IsRejected() throws Exception {
        check(28, confirm(1, "{\"items\":[{\"menu_item_id\":1,\"percent_eaten\":101}]}")); // 28-err-confirm-percent-101.json
    }

    @Test
    @Transactional
    void anAnalysisThatBelongsToAnotherMealIsNotFound() throws Exception {
        String body = """
                {"analysis_id": 999999, "items": [
                  {"menu_item_id": 7, "percent_eaten": 100}, {"menu_item_id": 6, "percent_eaten": 50},
                  {"menu_item_id": 10, "percent_eaten": 25}, {"menu_item_id": 5, "percent_eaten": 0}]}
                """;
        var response = mvc.perform(confirm(1, body)).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentAsString()).isEqualTo("{\"detail\":\"analysis not found for this meal\"}");
    }

    @Test
    @Transactional
    void confirmingWithoutAnAnalysisIsAllowed() throws Exception {
        String body = """
                {"items": [
                  {"menu_item_id": 7, "percent_eaten": 100}, {"menu_item_id": 6, "percent_eaten": 100},
                  {"menu_item_id": 10, "percent_eaten": 100}, {"menu_item_id": 5, "percent_eaten": 100}]}
                """;
        var response = mvc.perform(confirm(1, body)).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"overall_percent_eaten\":100").contains("\"adjusted_items\":[]");
    }

    @Test
    @Transactional
    void anUnknownMealIsNotFound() throws Exception {
        var response = mvc.perform(confirm(999999, "{\"items\":[]}")).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(404);
    }
}
