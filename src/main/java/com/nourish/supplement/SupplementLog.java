package com.nourish.supplement;

/** A supplement, with how many tablets one resident took on one day (0 if nothing was logged). */
public record SupplementLog(int id, String name, String nutrient, String unit, double amountPerTablet, int tablets) {}
