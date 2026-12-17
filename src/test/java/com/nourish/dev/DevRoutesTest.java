package com.nourish.dev;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

/** The demo-only reset routes. ApiTest turns them on with nourish.dev-endpoints=true. */
class DevRoutesTest extends ApiTest {

    // Meal 1 is resident 1's breakfast today. Resetting it works whether or not it was confirmed.
    @Test
    @Transactional
    void resetAMeal() throws Exception {
        check(45, post("/api/dev/reset-meal?resident_id=1&meal_type=breakfast")); // 45-dev-reset-meal.json
    }

    // Recording 46 was made after a weight was logged (72.0 for resident 1), so log one first.
    @Test
    @Transactional
    void resetWeight() throws Exception {
        mvc.perform(post("/api/residents/1/weight").contentType(MediaType.APPLICATION_JSON).content("{\"weight_kg\": 72.0}"));

        check(46, post("/api/dev/reset-weight")); // 46-dev-reset-weight.json: deleted 1
    }

    // Recording 47: two supplement logs existed (ids 1 and 3 for resident 1).
    @Test
    @Transactional
    void resetSupplements() throws Exception {
        mvc.perform(post("/api/residents/1/supplements").contentType(MediaType.APPLICATION_JSON).content("{\"1\": 2, \"3\": 1}"));

        check(47, post("/api/dev/reset-supplements")); // 47-dev-reset-supplements.json: deleted 2
    }

    @Test
    @Transactional
    void resetAMealThatWasConfirmedPutsItBackToServed() throws Exception {
        mvc.perform(post("/api/meals/1/confirm").contentType(MediaType.APPLICATION_JSON).content("""
                {"items": [{"menu_item_id": 7, "percent_eaten": 100}, {"menu_item_id": 6, "percent_eaten": 50},
                           {"menu_item_id": 10, "percent_eaten": 25}, {"menu_item_id": 5, "percent_eaten": 0}]}
                """));
        mvc.perform(post("/api/dev/reset-meal?resident_id=1&meal_type=breakfast"));
        var body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/meals/1"))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body).contains("\"status\":\"served\"");
    }
}
