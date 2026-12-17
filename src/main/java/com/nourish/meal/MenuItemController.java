package com.nourish.meal;

import com.nourish.resident.Resident;
import com.nourish.resident.ResidentRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MenuItemController {

    private final MealRepository meals;
    private final ResidentRepository residents;

    public MenuItemController(MealRepository meals, ResidentRepository residents) {
        this.meals = meals;
        this.residents = residents;
    }

    /**
     * The whole menu. With ?resident_id=N, each item also gets a safety label for that resident.
     * An id that matches nobody gives the plain menu, as Python did.
     * The return type is List<?> because the two answers have different item shapes.
     */
    @GetMapping("/api/menu-items")
    public List<?> menu(@RequestParam(name = "resident_id", required = false) Integer residentId) {
        List<MenuItem> items = meals.menu();
        Optional<Resident> resident = residentId == null ? Optional.empty() : residents.find(residentId);
        return resident.isPresent() ? MenuSafety.label(items, resident.get()) : items;
    }
}
