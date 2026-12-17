package com.nourish.resident;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;

/** Each route's answer must match the recording from the Python server. */
class ResidentRoutesTest extends ApiTest {

    @Test
    void listResidents() throws Exception {
        check(2, get("/api/residents")); // 02-residents.json
    }

    @Test
    void mealsOfEachResidentToday() throws Exception {
        check(3, get("/api/residents/1/meals")); // 03-resident-1-meals.json
        check(4, get("/api/residents/2/meals"));
        check(5, get("/api/residents/3/meals"));
    }

    @Test
    void mealsOfAnUnknownResidentIsNotFound() throws Exception {
        check(23, get("/api/residents/999999/meals")); // 23-err-meals-unknown-resident.json
    }

    @Test
    void mealsOnAnotherDate() throws Exception {
        // Not recorded, so check the shape by hand: a day in the demo history has 3 meals.
        var body = mvc.perform(get("/api/residents/1/meals?meal_date=2026-12-10"))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body).contains("\"meal_date\":\"2026-12-10\"");
        org.assertj.core.api.Assertions.assertThat(body.split("\"meal_type\"", -1)).hasSize(4); // 3 meals
    }
}
