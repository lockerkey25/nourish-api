package com.nourish.ai;

/** For one served food: can it be seen in the BEFORE photo? */
public record BeforeItemCheck(int menuItemId, boolean visible, String description, Confidence confidence) {}
