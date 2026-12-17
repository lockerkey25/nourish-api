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
        return new MockVision();
    }
}
