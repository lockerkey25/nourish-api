package com.nourish.meal;

import com.nourish.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Routes about one meal. */
@RestController
public class MealController {

    private final MealRepository meals;
    private final Clock clock;

    public MealController(MealRepository meals, Clock clock) {
        this.meals = meals;
        this.clock = clock;
    }

    // "unlogged" is a fixed word, so Spring picks this route before /api/meals/{mealId}.
    @GetMapping("/api/meals/unlogged")
    public List<UnloggedMeal> unlogged(@RequestParam("meal_type") String mealType,
            @RequestParam(name = "meal_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mealDate) {
        return meals.unlogged(mealType, mealDate != null ? mealDate : LocalDate.now(clock));
    }

    @GetMapping("/api/meals/{mealId}")
    public Meal get(@PathVariable int mealId) {
        return meals.find(mealId).orElseThrow(() -> ApiException.notFound("meal not found"));
    }
}
