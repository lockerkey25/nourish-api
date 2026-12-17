package com.nourish.ai;

import java.util.List;

/**
 * The AI's review of a resident's 30-day nutrition summary. Decision support for staff, not a diagnosis.
 * Rules decide what is flagged elsewhere; this only describes and explains.
 */
public record HealthAssessment(
        List<Flag> flags, List<Recommendation> recommendations, List<String> menuSuggestions, String summary) {

    /** @param severity "high" or "medium" */
    public record Flag(String condition, String severity, String reason) {}

    public record Recommendation(String action, String detail) {}
}
