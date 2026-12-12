package com.nourish.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

// A plain unit test: no Spring, no database. It just calls a method and checks the answer.
class DietRulesTest {

    // A made-up resident: needs soft food, low sodium, allergic to fish.
    private final Resident resident =
            new Resident("Mr. Test", "soft", List.of("low_sodium"), List.of("fish"));

    private static MenuItem item(String name, String texture, List<String> allergens, double sodiumMg) {
        return new MenuItem(1, name, texture, allergens, sodiumMg, 1.0);
    }

    @Test
    void safeTrayHasNoAlerts() {
        var tray = List.of(item("Mashed potato", "pureed", List.of(), 200));

        assertThat(DietRules.checkTray(resident, tray, List.of())).isEmpty();
    }

    @Test
    void flagsAnAllergen() {
        var tray = List.of(item("Salmon", "soft", List.of("fish"), 100));

        assertThat(DietRules.checkTray(resident, tray, List.of()))
                .containsExactly(new DietAlert("high", "allergy", 1,
                        "Salmon contains fish; Mr. Test has a documented fish allergy."));
    }

    @Test
    void flagsATextureThatIsNotModifiedEnough() {
        var tray = List.of(item("Toast", "regular", List.of(), 100));

        assertThat(DietRules.checkTray(resident, tray, List.of()))
                .containsExactly(new DietAlert("high", "texture", 1,
                        "Toast is regular texture; Mr. Test requires soft."));
    }

    @Test
    void sodiumLimitIsAllowedButAnythingOverIsFlagged() {
        var atLimit = List.of(item("Soup", "soft", List.of(), 600));
        var overLimit = List.of(item("Soup", "soft", List.of(), 612.5));

        assertThat(DietRules.checkTray(resident, atLimit, List.of())).isEmpty();
        // Python prints 612.5 as "612" (round half to even), so Java must too.
        assertThat(DietRules.checkTray(resident, overLimit, List.of()))
                .extracting(DietAlert::message)
                .containsExactly("Soup has ~612 mg sodium (low-sodium limit 600 mg per item).");
    }

    @Test
    void sortsUnlistedItemsIntoThreeKinds() {
        var extras = List.of("Fish sticks", "Potato chips", "Banana");

        assertThat(DietRules.checkTray(resident, List.of(), extras))
                .extracting(DietAlert::kind)
                .containsExactly("allergy", "low_sodium", "unexpected_item");
    }
}
