package com.nourish.meal;

import com.nourish.nutrition.Nutrients;
import java.util.List;

/**
 * @param adjustedItems the menu item ids where staff changed the AI's estimate
 */
public record ConfirmResponse(int mealId, int overallPercentEaten, Nutrients totalsConsumed, List<Integer> adjustedItems) {}
