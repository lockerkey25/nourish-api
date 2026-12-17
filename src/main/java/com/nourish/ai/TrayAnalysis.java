package com.nourish.ai;

import java.util.List;

/**
 * What the AI returns when it compares the BEFORE and AFTER photos of a tray.
 * The AI's output is treated as untrusted: AnalysisBuilder drops unknown ids, clamps values and
 * flags anything unsure for staff to review.
 *
 * This is also the shape saved in meal_analyses.raw_json, so the audit trail shows exactly
 * what the AI said.
 */
public record TrayAnalysis(
        String beforeInventory,
        boolean sameTray,
        ImageQuality beforeQuality,
        ImageQuality afterQuality,
        List<ItemEstimate> items,
        List<ExtraItem> extraItems,
        String notes) {}
