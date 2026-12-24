package com.nourish.history;

import java.util.List;
import java.util.Objects;

/**
 * Rule: has the resident lost 5% or more of their weight within 30 days?
 * A common screening threshold in long-term care. A dietitian must review it before real use.
 */
final class WeightTrend {

    static final int WINDOW_DAYS = 30;
    static final double SIGNIFICANT_LOSS = 0.05;

    private WeightTrend() {}

    /** @param weights one entry per day, oldest first, null where nobody was weighed */
    static boolean significantLoss(List<Double> weights) {
        List<Double> recent = weights.subList(Math.max(0, weights.size() - WINDOW_DAYS), weights.size())
                .stream().filter(Objects::nonNull).toList();
        if (recent.size() < 2) {
            return false;
        }
        double first = recent.get(0);
        double latest = recent.get(recent.size() - 1);
        return (first - latest) / first >= SIGNIFICANT_LOSS;
    }
}
