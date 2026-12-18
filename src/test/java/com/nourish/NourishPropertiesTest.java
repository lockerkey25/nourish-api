package com.nourish;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * effectiveMode() decides whether the app actually calls Gemini. A missing API key must always
 * win and force mock mode, no matter what NOURISH_MODE says - this is the one guard that stops a
 * misconfigured deployment from throwing live-call failures at every request.
 */
class NourishPropertiesTest {

    private NourishProperties withKeyAndMode(String apiKey, String mode) {
        NourishProperties.Gemini gemini = new NourishProperties.Gemini(
                apiKey, "model", "fallback-model", "MEDIUM", "https://example.invalid", "cache");
        return new NourishProperties(mode, null, false, gemini);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void missingOrBlankKeyForcesMockEvenWhenModeIsLive(String blankKey) {
        assertThat(withKeyAndMode(blankKey, "live").effectiveMode()).isEqualTo("mock");
    }

    @Test
    void realKeyWithLiveModeIsLive() {
        assertThat(withKeyAndMode("real-key", "live").effectiveMode()).isEqualTo("live");
    }

    @Test
    void realKeyWithMockModeStaysMock() {
        assertThat(withKeyAndMode("real-key", "mock").effectiveMode()).isEqualTo("mock");
    }

    @Test
    void modeIsLowercasedRegardlessOfConfiguredCasing() {
        assertThat(withKeyAndMode("real-key", "LIVE").effectiveMode()).isEqualTo("live");
        assertThat(withKeyAndMode("real-key", "Mock").effectiveMode()).isEqualTo("mock");
    }
}
