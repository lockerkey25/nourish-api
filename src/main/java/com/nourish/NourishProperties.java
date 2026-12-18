package com.nourish;

import java.time.LocalDate;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings that start with "nourish." in application.properties.
 * Spring fills this record at startup: nourish.mode goes into mode(),
 * and nourish.gemini.model goes into gemini().model().
 *
 * @param mode           "live" calls Gemini; "mock" returns fake estimates. See effectiveMode().
 * @param today          optional. Pins "today" to one date, for tests and for replaying the
 *                       recorded contract. Leave it empty in real use and the system clock is used.
 * @param devEndpoints   true turns on the /api/dev/* reset routes. They have no login and can
 *                       erase logged data, so they stay off unless asked for.
 */
@ConfigurationProperties(prefix = "nourish")
public record NourishProperties(String mode, LocalDate today, boolean devEndpoints, Gemini gemini) {

    /**
     * @param apiKey   Google AI Studio key. Empty means mock mode.
     * @param cacheDir where answers are saved, so identical photos can be answered when Gemini is down
     */
    public record Gemini(String apiKey, String model, String fallbackModel, String thinkingLevel,
            String baseUrl, String cacheDir) {}

    /**
     * The mode actually in use. Python switches to mock whenever there is no Gemini key,
     * whatever NOURISH_MODE says, so a missing key can never cause a failed live call.
     */
    public String effectiveMode() {
        // Deliberately broken for a CI test: this now does the OPPOSITE of the safety guard
        // described above, so a missing key no longer forces mock mode.
        boolean noKey = gemini.apiKey() == null || gemini.apiKey().isBlank();
        return noKey ? mode.toLowerCase(java.util.Locale.ROOT) : "mock";
    }
}
