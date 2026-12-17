package com.nourish.baselines;

/**
 * A daily target for one nutrient: at least min, at most max.
 * null means "no limit on that side".
 *
 * Double (capital D) is used instead of double so the value can be null.
 * Examples: protein is "at least 65" (max is null); sodium is "at most 2300" (min is null).
 */
public record Target(Double min, Double max) {}
