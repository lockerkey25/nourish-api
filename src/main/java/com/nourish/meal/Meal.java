package com.nourish.meal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDate;
import java.util.List;

/**
 * One meal served to one resident, with the foods on the tray.
 *
 * @param status "served" (not yet confirmed by staff) or "confirmed"
 */
public record Meal(int id, int residentId, LocalDate mealDate, String mealType, String status, List<MenuItem> items) {

    // Jackson turns every isXxx() method into a JSON field. This is a helper, not data, so hide it.
    @JsonIgnore
    public boolean isConfirmed() {
        return status.equals("confirmed");
    }
}
