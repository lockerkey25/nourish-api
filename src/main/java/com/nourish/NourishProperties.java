package com.nourish;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings that start with "nourish." in application.properties.
 * Spring fills this record at startup: nourish.mode goes into mode(),
 * and nourish.gemini.model goes into gemini().model().
 */
@ConfigurationProperties(prefix = "nourish")
public record NourishProperties(String mode, Gemini gemini) {

    public record Gemini(String model) {}
}
