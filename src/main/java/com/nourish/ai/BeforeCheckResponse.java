package com.nourish.ai;

import com.nourish.rules.DietAlert;
import java.util.List;

/**
 * The answer to POST /api/meals/{id}/check-before: what the BEFORE photo shows, and any problems
 * the rules find before the resident starts eating.
 *
 * @param quality              "ok", "blurry", ...
 * @param extraItems           names of foods seen that are not on the menu
 * @param dietAlerts           allergy, texture and sodium problems, decided by the rules and not the AI
 * @param preferenceConflicts  foods on the tray that the resident dislikes, such as "Lemon wedge — dislikes lemons"
 */
public record BeforeCheckResponse(
        String quality,
        List<VisibleItem> menuItemsVisible,
        List<String> extraItems,
        List<DietAlert> dietAlerts,
        List<String> preferenceConflicts) {

    /** @param confidence null if the AI gave none */
    public record VisibleItem(int id, String name, boolean visible, String description, Confidence confidence) {}
}
