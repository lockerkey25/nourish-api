package com.nourish.ai;

import com.fasterxml.jackson.annotation.JsonValue;

/** What the AI says about a photo. Written in JSON as "ok", "blurry", "partial", "too_dark" or "not_food". */
public enum ImageQuality {
    OK("ok"), BLURRY("blurry"), PARTIAL("partial"), TOO_DARK("too_dark"), NOT_FOOD("not_food"), UNKNOWN("unknown");

    private final String json;

    ImageQuality(String json) {
        this.json = json;
    }

    @JsonValue
    public String json() {
        return json;
    }
}
