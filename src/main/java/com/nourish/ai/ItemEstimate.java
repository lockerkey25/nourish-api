package com.nourish.ai;

/**
 * The AI's estimate for one menu item.
 *
 * @param visibleInBefore false means the item was not on the tray, so the percent means nothing
 * @param percentEaten    0 to 100, how much of the served portion is gone
 */
public record ItemEstimate(
        int menuItemId,
        boolean visibleInBefore,
        String beforeDescription,
        String afterDescription,
        int percentEaten,
        Confidence confidence,
        String observation) {}
