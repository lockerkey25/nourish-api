package com.nourish.rules;

import java.util.List;

/** Only the facts about a resident that the diet rules need. */
public record Resident(String name, String texture, List<String> dietFlags, List<String> allergies) {}
