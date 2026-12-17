package com.nourish.meal;

import com.nourish.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    /**
     * Replaces the foods of a meal that staff have not confirmed yet.
     * Body: {"menu_item_ids": [9, 11, 17]}. Returns the updated meal.
     */
    @PutMapping("/api/meals/{mealId}/items")
    public Meal replaceItems(@PathVariable int mealId, @RequestBody Map<String, Object> body) {
        Meal meal = meals.find(mealId).orElseThrow(() -> ApiException.notFound("meal not found"));
        if (meal.isConfirmed()) {
            throw ApiException.unprocessable("cannot edit a confirmed meal");
        }
        meals.replaceItems(mealId, menuItemIds(body.get("menu_item_ids")));
        return meals.find(mealId).orElseThrow();
    }

    // A missing list means "no foods", as in Python (body.get("menu_item_ids", [])).
    private static List<Integer> menuItemIds(Object value) {
        List<Integer> ids = new ArrayList<>();
        if (value == null) {
            return ids;
        }
        if (!(value instanceof List<?> list)) {
            throw ApiException.unprocessable("menu_item_ids must be a list of ids");
        }
        for (Object id : list) {
            if (!(id instanceof Number n)) {
                throw ApiException.unprocessable("menu_item_ids must be a list of ids");
            }
            ids.add(n.intValue());
        }
        return ids;
    }
}
