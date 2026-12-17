package com.nourish.meal;

import com.nourish.nutrition.PythonMath;
import com.nourish.resident.Resident;
import com.nourish.rules.DietRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Labels each menu item safe, warning or block for one resident. Ported from list_menu_items
 * in main.py. Rules decide; the AI is not involved.
 *
 *   block   an allergy, or a texture that is not modified enough
 *   warning a high-sodium item for a low-sodium resident, or a food the resident dislikes
 *   safe    none of the above
 *
 * KNOWN INCONSISTENCY, KEPT ON PURPOSE: this checks sodium for ONE serving, while the tray
 * check (DietRules.checkTray) multiplies by the number of servings. Do not make them match
 * until the app's behaviour is agreed.
 */
public final class MenuSafety {

    private MenuSafety() {}

    public static List<MenuItemWithSafety> label(List<MenuItem> items, Resident resident) {
        var allergies = new TreeSet<>(resident.allergies());
        int residentLevel = DietRules.textureLevel(resident.texture());
        boolean lowSodium = resident.dietFlags().contains("low_sodium");
        List<String> preferences = resident.preferences().stream().map(p -> p.toLowerCase(Locale.ROOT)).toList();

        List<MenuItemWithSafety> result = new ArrayList<>();
        for (MenuItem item : items) {
            List<String> warnings = new ArrayList<>();
            String level = "safe";

            // An allergy is a hard block. TreeSet keeps the names in alphabetical order.
            var hits = allergies.stream().filter(item.allergens()::contains).toList();
            if (!hits.isEmpty()) {
                level = "block";
                warnings.add("Contains " + String.join(", ", hits) + " \u2014 resident is allergic.");
            }
            // So is a texture that is not modified enough.
            if (DietRules.textureLevel(item.texture()) < residentLevel) {
                level = "block";
                warnings.add(item.texture() + " texture; resident needs " + resident.texture() + ".");
            }
            // High sodium is a warning, unless the item is already blocked.
            if (lowSodium && item.sodiumMg() > DietRules.LOW_SODIUM_ITEM_LIMIT_MG) {
                if (!level.equals("block")) {
                    level = "warning";
                }
                warnings.add("High sodium (" + PythonMath.roundToInt(item.sodiumMg()) + " mg); resident is low-sodium.");
            }
            // A disliked food is a warning: any word of the preference (longer than 3 letters) in the item's name.
            for (String preference : preferences) {
                if (mentionsAnyWord(item.name().toLowerCase(Locale.ROOT), preference)) {
                    if (!level.equals("block")) {
                        level = "warning";
                    }
                    warnings.add("Resident preference: " + preference + ".");
                }
            }
            result.add(new MenuItemWithSafety(item, level, warnings));
        }
        return result;
    }

    // True if any word longer than 3 letters in the preference appears inside the name.
    private static boolean mentionsAnyWord(String name, String preference) {
        for (String word : preference.split("\\s+")) {
            if (word.length() > 3 && name.contains(word)) {
                return true;
            }
        }
        return false;
    }
}
