package com.nourish.baselines;

import java.time.LocalDate;
import java.util.List;

/**
 * Only the facts about a resident that the nutrient targets depend on.
 *
 * LocalDate is Java's type for a calendar date with no time of day (2026-12-11).
 * conditions are free text such as "type 2 diabetes". dietFlags are short codes such as "low_sodium".
 *
 * The diet rules use a different record, rules.Resident, which holds other facts (texture,
 * allergies). Each piece takes only what it needs, which keeps the pieces independent.
 */
public record ResidentProfile(String sex, LocalDate dob, List<String> conditions, List<String> dietFlags) {}
