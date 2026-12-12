package com.nourish.rules;

import java.util.List;

/** A food on the tray. servings is 1.0 for a normal portion. */
public record MenuItem(int id, String name, String texture, List<String> allergens,
        double sodiumMg, double servings) {}
