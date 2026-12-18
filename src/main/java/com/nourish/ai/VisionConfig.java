package com.nourish.ai;

import com.nourish.NourishProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chooses which Vision the app uses: the fake one in mock mode (no Gemini key, or
 * NOURISH_MODE=mock), the real one otherwise.
 */
@Configuration
class VisionConfig {

    @Bean
    Vision vision(NourishProperties properties) {
        // effectiveMode() returns "mock" whenever there is no Gemini key, whatever NOURISH_MODE
        // says, so a missing key can never cause a failed live call.
        if ("live".equals(properties.effectiveMode())) {
            return new GeminiVision(properties);
        }
        return new MockVision();
    }
}
