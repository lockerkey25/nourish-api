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
}
