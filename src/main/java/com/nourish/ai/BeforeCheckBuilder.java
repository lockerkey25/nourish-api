package com.nourish.ai;

import com.nourish.meal.Meal;
import com.nourish.meal.MenuItem;
import com.nourish.resident.Resident;
import com.nourish.rules.DietRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the check-before answer. Ported from check_before in main.py. */
public final class BeforeCheckBuilder {

    private BeforeCheckBuilder() {}

    public static BeforeCheckResponse build(Meal meal, Resident resident, BeforeCheck result) {
        Map<Integer, MenuItem> itemMap = new HashMap<>();
        meal.items().forEach(item -> itemMap.put(item.id(), item));

        // The rules look at everything that was SERVED, whether or not it is visible, because an
        // allergy or texture problem exists either way. Extra foods are checked by name.
        var alerts = DietRules.checkTray(resident.forDietRules(),
                meal.items().stream().map(MenuItem::forDietRules).toList(), result.extraItems());

        // Everything seen on the tray: visible menu foods, then the extras.
        List<String> trayNames = new ArrayList<>();
        for (BeforeItemCheck check : result.items()) {
            if (check.visible() && itemMap.containsKey(check.menuItemId())) {
                trayNames.add(itemMap.get(check.menuItemId()).name());
            }
        }
        trayNames.addAll(result.extraItems());

        List<String> conflicts = new ArrayList<>();
        for (String preference : resident.preferences()) {
            String preferenceLower = preference.toLowerCase(Locale.ROOT);
            // A word of the preference appears in the food's name ("lemons" in "Lemon wedge")...
            for (String name : trayNames) {
                if (hasLongWordIn(preferenceLower, name.toLowerCase(Locale.ROOT))) {
                    addOnce(conflicts, name + " \u2014 " + preference);
                }
            }
            // ...or a word of the food's name appears in the preference.
            for (String name : trayNames) {
                if (hasLongWordIn(name.toLowerCase(Locale.ROOT), preferenceLower)) {
                    addOnce(conflicts, name + " \u2014 " + preference);
                }
            }
        }

        List<BeforeCheckResponse.VisibleItem> visible = result.items().stream()
                .map(check -> new BeforeCheckResponse.VisibleItem(
                        check.menuItemId(),
                        itemMap.containsKey(check.menuItemId()) ? itemMap.get(check.menuItemId()).name() : String.valueOf(check.menuItemId()),
                        check.visible(), check.description(), check.confidence()))
                .toList();
        return new BeforeCheckResponse(result.quality().json(), visible, result.extraItems(), alerts, conflicts);
    }

    // True if any word longer than 3 letters in "words" appears inside "text".
    private static boolean hasLongWordIn(String words, String text) {
        for (String word : words.split("\\s+")) {
            if (word.length() > 3 && text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static void addOnce(List<String> list, String value) {
        if (!list.contains(value)) {
            list.add(value);
        }
    }
}
