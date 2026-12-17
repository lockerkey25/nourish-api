package com.nourish.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Diet restriction checks, ported from legacy-python/app/diet_rules.py.
 * Rules decide; the AI only reports what it sees.
 *
 * No Spring and no database here: data goes in, a list of alerts comes out.
 * That makes it the easiest kind of code to test.
 */
public final class DietRules {

    // Higher = more modified. A resident can safely eat anything at or above their level.
    private static final Map<String, Integer> TEXTURE_LEVEL =
            Map.of("regular", 0, "soft", 1, "minced", 2, "pureed", 3);

    /** A low-sodium resident should not get more than this much sodium in one item. */
    public static final int LOW_SODIUM_ITEM_LIMIT_MG = 600;

    // Keywords used to match free-text unlisted items against resident allergies.
    private static final Map<String, List<String>> ALLERGEN_KEYWORDS = Map.of(
            "fish", List.of("fish", "salmon", "tuna", "cod", "tilapia"),
            "dairy", List.of("milk", "cheese", "yogurt", "butter", "cream", "ice cream"),
            "egg", List.of("egg"),
            "gluten", List.of("bread", "toast", "roll", "cracker", "pasta", "noodle", "cookie"),
            "nuts", List.of("nut", "peanut", "almond", "walnut", "pecan"));

    private static final List<String> SODIUM_KEYWORDS =
            List.of("salt", "soy sauce", "chips", "pickle", "ketchup");

    private DietRules() {} // only static methods, so nobody needs to create one

    /**
     * How modified a texture is: regular 0, soft 1, minced 2, pureed 3.
     * Throws if the texture is not one of these four, as Python's dict lookup did.
     */
    public static int textureLevel(String texture) {
        return TEXTURE_LEVEL.get(texture);
    }

    public static List<DietAlert> checkTray(Resident resident, List<MenuItem> items, List<String> unexpected) {
        List<DietAlert> alerts = new ArrayList<>();
        var allergies = new TreeSet<>(resident.allergies()); // a sorted set without duplicates
        int residentLevel = TEXTURE_LEVEL.get(resident.texture());
        boolean lowSodium = resident.dietFlags().contains("low_sodium");

        // 1. Foods that were on the menu
        for (MenuItem item : items) {
            var hits = allergies.stream().filter(item.allergens()::contains).toList();
            if (!hits.isEmpty()) {
                String names = String.join(", ", hits);
                alerts.add(new DietAlert("high", "allergy", item.id(),
                        "%s contains %s; %s has a documented %s allergy."
                                .formatted(item.name(), names, resident.name(), names)));
            }
            if (TEXTURE_LEVEL.get(item.texture()) < residentLevel) {
                alerts.add(new DietAlert("high", "texture", item.id(),
                        "%s is %s texture; %s requires %s."
                                .formatted(item.name(), item.texture(), resident.name(), resident.texture())));
            }
            if (lowSodium && item.sodiumMg() * item.servings() > LOW_SODIUM_ITEM_LIMIT_MG) {
                alerts.add(new DietAlert("medium", "low_sodium", item.id(),
                        "%s has ~%s mg sodium (low-sodium limit %d mg per item)."
                                .formatted(item.name(), wholeNumber(item.sodiumMg()), LOW_SODIUM_ITEM_LIMIT_MG)));
            }
        }

        // 2. Things seen on the tray that were not on the menu
        for (String extra : unexpected) {
            String text = extra.toLowerCase(Locale.ROOT);
            var hits = allergies.stream()
                    .filter(a -> mentionsAny(text, ALLERGEN_KEYWORDS.getOrDefault(a, List.of(a))))
                    .toList();
            if (!hits.isEmpty()) {
                alerts.add(new DietAlert("high", "allergy", null,
                        "Unlisted item on tray ('%s') may contain %s; resident is allergic."
                                .formatted(extra, String.join(", ", hits))));
            } else if (lowSodium && mentionsAny(text, SODIUM_KEYWORDS)) {
                alerts.add(new DietAlert("medium", "low_sodium", null,
                        "Unlisted high-sodium item on tray ('%s'); resident is low-sodium.".formatted(extra)));
            } else {
                alerts.add(new DietAlert("medium", "unexpected_item", null,
                        "Unlisted item on tray: '%s'. Please verify it is allowed.".formatted(extra)));
            }
        }
        return alerts;
    }

    private static boolean mentionsAny(String text, List<String> keywords) {
        return keywords.stream().anyMatch(text::contains);
    }

    // Rounds like Python's f"{x:.0f}": an exact half goes to the even number.
    // Java's usual formatting would turn 612.5 into 613.
    private static String wholeNumber(double value) {
        return new BigDecimal(value).setScale(0, RoundingMode.HALF_EVEN).toPlainString();
    }
}
