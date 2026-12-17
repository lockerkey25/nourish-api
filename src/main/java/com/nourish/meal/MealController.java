package com.nourish.meal;

import com.nourish.web.ApiException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Routes about one meal. */
@RestController
public class MealController {

    private final MealRepository meals;

    public MealController(MealRepository meals) {
        this.meals = meals;
    }

    @GetMapping("/api/meals/{mealId}")
    public Meal get(@PathVariable int mealId) {
        return meals.find(mealId).orElseThrow(() -> ApiException.notFound("meal not found"));
    }
}
