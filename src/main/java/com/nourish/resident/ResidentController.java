package com.nourish.resident;

import com.nourish.meal.Meal;
import com.nourish.meal.MealRepository;
import com.nourish.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Routes about residents. Keep it thin: ask the repository, return the answer. */
@RestController
public class ResidentController {

    private final ResidentRepository residents;
    private final MealRepository meals;
    private final Clock clock;

    public ResidentController(ResidentRepository residents, MealRepository meals, Clock clock) {
        this.residents = residents;
        this.meals = meals;
        this.clock = clock;
    }

    @GetMapping("/api/residents")
    public List<Resident> list() {
        return residents.findAll();
    }

    // {residentId} in the path is passed in as the method argument. meal_date is optional (?meal_date=2026-12-11).
    // @DateTimeFormat says the date is written 2026-12-11. Without it Spring would expect a locale format.
    @GetMapping("/api/residents/{residentId}/meals")
    public List<Meal> meals(@PathVariable int residentId,
            @RequestParam(name = "meal_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mealDate) {
        residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));
        return meals.findForResident(residentId, mealDate != null ? mealDate : LocalDate.now(clock));
    }
}
