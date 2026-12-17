package com.nourish.meal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;

class MealRoutesTest extends ApiTest {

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
}
