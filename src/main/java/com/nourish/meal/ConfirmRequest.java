package com.nourish.meal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * What the app sends to confirm a meal: how much of each food was eaten, and optionally which
 * AI analysis the staff member was looking at.
 *
 * The @NotNull, @Min and @Max annotations are checks. If one fails, Spring rejects the request
 * before the route runs, and ApiExceptionHandler answers with a 422.
 * The percent is Integer (not int) so a missing value is null and fails @NotNull, instead of
 * quietly becoming 0.
 */
public record ConfirmRequest(Integer analysisId, @NotNull @Valid List<@Valid Item> items) {

    public record Item(@NotNull Integer menuItemId, @NotNull @Min(0) @Max(100) Integer percentEaten) {}
}
