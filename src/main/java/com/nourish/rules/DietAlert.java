package com.nourish.rules;

/** One warning for staff. menuItemId is Integer (not int) because it can be empty (null). */
public record DietAlert(String severity, String kind, Integer menuItemId, String message) {}
