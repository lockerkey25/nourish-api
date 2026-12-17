package com.nourish.ai;

import java.util.List;

/** What the AI sees in a single BEFORE photo: the quality, which served foods are there, and any extra foods. */
public record BeforeCheck(String inventory, ImageQuality quality, List<BeforeItemCheck> items, List<String> extraItems) {}
