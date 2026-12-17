package com.nourish.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

/** The 30-day history that the app charts. Only staff-confirmed intake counts. */
class IntakeHistoryRoutesTest extends ApiTest {

    // Three residents: Mr. Okafor eats well but high sodium, Mrs. Lindqvist declines, Mr. Tanaka has kidney disease.
    @Test
    void thirtyDaysForEachResident() throws Exception {
        check(16, get("/api/residents/1/intake-history")); // 16-intake-history-resident-1.json
        check(17, get("/api/residents/2/intake-history"));
        check(18, get("/api/residents/3/intake-history"));
    }

    @Test
    void aShorterWindow() throws Exception {
        check(19, get("/api/residents/1/intake-history?days=7")); // 19-intake-history-7days.json
    }

    // days is kept between 1 and 90 instead of failing.
    @Test
    void daysOutsideTheLimitsAreClamped() throws Exception {
        check(20, get("/api/residents/1/intake-history?days=0"));   // clamped to 1
        check(21, get("/api/residents/1/intake-history?days=500")); // clamped to 90
    }

    @Test
    void anUnknownResidentIsNotFound() throws Exception {
        var response = mvc.perform(get("/api/residents/999999/intake-history")).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentAsString()).isEqualTo("{\"detail\":\"resident not found\"}");
    }

    // Recording 44 was taken after the write flow: meal 1 confirmed, a weight, and two supplements.
    // Today then has one confirmed meal out of three, so it is still not a "complete" day.
    @Test
    @Transactional
    void afterConfirmingAMealAndLoggingWeightAndSupplements() throws Exception {
        mvc.perform(post("/api/meals/1/confirm").contentType(MediaType.APPLICATION_JSON).content("""
                {"items": [{"menu_item_id": 7, "percent_eaten": 100}, {"menu_item_id": 6, "percent_eaten": 50},
                           {"menu_item_id": 10, "percent_eaten": 25}, {"menu_item_id": 5, "percent_eaten": 0}]}
                """));
        mvc.perform(post("/api/residents/1/weight").contentType(MediaType.APPLICATION_JSON).content("{\"weight_kg\": 72.0}"));
        mvc.perform(post("/api/residents/1/supplements").contentType(MediaType.APPLICATION_JSON).content("{\"1\": 2, \"3\": 1}"));

        check(44, get("/api/residents/1/intake-history")); // 44-intake-history-resident-1-after-writes.json
    }
}
