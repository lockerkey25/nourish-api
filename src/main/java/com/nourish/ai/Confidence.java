package com.nourish.ai;

import com.fasterxml.jackson.annotation.JsonValue;

/** How sure the AI is about an estimate. Written in JSON as "high", "medium" or "low". */
public enum Confidence {
    HIGH("high"), MEDIUM("medium"), LOW("low");

    private final String json;

    Confidence(String json) {
        this.json = json;
    }

    // @JsonValue: use this text in JSON instead of the constant's name (HIGH).
    @JsonValue
    public String json() {
        return json;
    }
}
