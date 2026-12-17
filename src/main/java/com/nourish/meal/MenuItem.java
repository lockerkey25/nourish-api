package com.nourish.meal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nourish.nutrition.Nutrients;
import com.nourish.nutrition.ServedItem;
import java.util.List;

/**
 * A food on the menu: its nutrients per standard serving.
 *
 * The same record is used in two places:
 *   - the menu catalogue (GET /api/menu-items), where servings is null and left out of the JSON
 *   - the foods of one meal (GET /api/meals/1), where servings says how many were put on the tray
 *
 * Double (capital D) can be null; double cannot. fdcId is Integer for the same reason: it is
 * empty for every item today, and the JSON must still contain "fdc_id": null.
 *
 * The two vitamin fields carry explicit JSON names, because Jackson's snake_case setting would
 * turn vitaminCMg into "vitamin_cmg".
 */
public record MenuItem(
        int id,
        String name,
        String foodGroup,
        String texture,
        List<String> allergens,
        double kcal,
        double proteinG,
        double fatG,
        double cholesterolMg,
        double ironMg,
        double calciumMg,
        double sodiumMg,
        double sugarG,
        @JsonProperty("vitamin_c_mg") double vitaminCMg,
        @JsonProperty("vitamin_d_mcg") double vitaminDMcg,
        double vitaminB12Mcg,
        Integer fdcId,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double servings) {

    /** The nutrients in one serving, in the form NutritionMath uses. */
    public Nutrients perServing() {
        return new Nutrients(kcal, proteinG, fatG, cholesterolMg, ironMg, calciumMg,
                sodiumMg, sugarG, vitaminCMg, vitaminDMcg, vitaminB12Mcg);
    }

    /** This food as one portion on a tray. A missing servings count means 1. */
    public ServedItem toServedItem() {
        return new ServedItem(id, perServing(), servings == null ? 1.0 : servings);
    }

    /** The few facts the diet rules need. */
    public com.nourish.rules.MenuItem forDietRules() {
        return new com.nourish.rules.MenuItem(id, name, texture, allergens, sodiumMg, servings == null ? 1.0 : servings);
    }
}
