package com.nourish.ai;

import com.nourish.nutrition.Nutrients;
import com.nourish.rules.DietAlert;
import java.util.List;

/**
 * The answer to POST /api/meals/{id}/analyze: the AI's estimate, checked and ready for staff to review.
 *
 * @param source              "gemini", "cache" or "mock"
 * @param overallPercentEaten null when nothing could be worked out
 * @param reviewReasons       plain sentences saying why staff should look more closely
 * @param extraItems          seen on the tray but not on the menu. Not counted in the nutrients.
 */
public record AnalyzeResponse(
        int analysisId,
        int mealId,
        int residentId,
        String source,
        String model,
        Integer overallPercentEaten,
        List<AnalyzedItem> items,
        Nutrients totalsConsumed,
        Nutrients totalsServed,
        List<DietAlert> dietAlerts,
        List<String> reviewReasons,
        List<ExtraItem> extraItems,
        String notes) {}
