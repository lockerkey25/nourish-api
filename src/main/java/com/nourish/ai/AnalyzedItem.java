package com.nourish.ai;

import com.nourish.nutrition.Nutrients;

/**
 * One served food in an analysis answer.
 *
 * @param percentEaten null when the AI skipped the food or could not see it. That is "unknown", not 0%.
 * @param needsReview  true when staff should look: no percent, or the AI was unsure
 */
public record AnalyzedItem(
        int menuItemId,
        String name,
        String foodGroup,
        Integer percentEaten,
        Confidence confidence,
        String observation,
        boolean needsReview,
        Nutrients served,
        Nutrients consumed) {}
