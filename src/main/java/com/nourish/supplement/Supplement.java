package com.nourish.supplement;

/** A kind of supplement tablet: which nutrient it adds, and how much per tablet. */
public record Supplement(int id, String name, String nutrient, String unit, double amountPerTablet) {}
