package com.nourish.ai;

/** A food seen on the tray that is not on the menu, with how much of it was eaten. */
public record ExtraItem(String name, String foodGroup, int percentEaten, Confidence confidence) {}
