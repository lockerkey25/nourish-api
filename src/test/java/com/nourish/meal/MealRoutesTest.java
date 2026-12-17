package com.nourish.meal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

class MealRoutesTest extends ApiTest {

    @Autowired
    JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder replaceItems(int mealId, String body) {
        return put("/api/meals/" + mealId + "/items").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void oneMealWithItsFoods() throws Exception {
        check(8, get("/api/meals/1")); // 08-meal-1.json
    }

    @Test
    void anUnknownMealIsNotFound() throws Exception {
        check(24, get("/api/meals/999999")); // 24-err-unknown-meal.json
    }

    // Residents with a meal that is served but not yet confirmed, in room order.
    @Test
    void unloggedMealsByType() throws Exception {
        check(6, get("/api/meals/unlogged?meal_type=breakfast")); // 06-unlogged-breakfast.json
        check(7, get("/api/meals/unlogged?meal_type=lunch"));
    }

    // meal_type is required. Spring checks that, and the answer is a 422 like FastAPI's.
    @Test
    void unloggedNeedsAMealType() throws Exception {
        org.assertj.core.api.Assertions.assertThat(mvc.perform(get("/api/meals/unlogged")).andReturn().getResponse().getStatus())
                .isEqualTo(422);
    }

    // Meal 4 is Mrs. Lindqvist's breakfast. The answer is the meal with its new foods.
    @Test
    @Transactional
    void replacingTheFoodsOfAMeal() throws Exception {
        check(38, replaceItems(4, "{\"menu_item_ids\":[9,11,17]}")); // 38-meal-4-update-items.json
    }

    // Recording 36 happened after meal 1 was confirmed. Here the status is set directly,
    // because the confirm route is a separate piece. @Transactional undoes it afterwards.
    @Test
    @Transactional
    void aConfirmedMealCannotBeEdited() throws Exception {
        jdbc.update("UPDATE meals SET status = 'confirmed' WHERE id = 1");

        check(36, replaceItems(1, "{\"menu_item_ids\":[1,2]}")); // 36-err-edit-confirmed-meal.json
    }

    @Test
    @Transactional
    void editingAnUnknownMealIsNotFound() throws Exception {
        var response = mvc.perform(replaceItems(999999, "{\"menu_item_ids\":[1]}")).andReturn().getResponse();

        org.assertj.core.api.Assertions.assertThat(response.getStatus()).isEqualTo(404);
    }

    // An unknown menu item id is refused, and the old foods stay: the delete is undone with the failed insert.
    @Test
    @Transactional
    void anUnknownMenuItemIsRejected() throws Exception {
        var response = mvc.perform(replaceItems(4, "{\"menu_item_ids\":[9999]}")).andReturn().getResponse();

        org.assertj.core.api.Assertions.assertThat(response.getStatus()).isEqualTo(422);
    }
}

