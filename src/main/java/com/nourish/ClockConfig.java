package com.nourish;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Where "today" comes from.
 *
 * Every date in the app (which day's meals, the 30-day window, the demo data) goes through
 * one Clock, so a test can freeze it. The contract was recorded on 2026-12-11, and the
 * recorded dates only match if the replay also thinks it is 2026-12-11.
 *
 * Nothing else should call LocalDate.now() with no argument.
 */
@Configuration
class ClockConfig {

    // @Bean = "Spring, call this method once and keep the result. Hand it to anyone who asks for a Clock."
    @Bean
    Clock clock(NourishProperties props) {
        if (props.today() != null) {
            // A clock stuck at midday on the chosen date. UTC, so the date never shifts.
            return Clock.fixed(props.today().atTime(12, 0).toInstant(java.time.ZoneOffset.UTC), ZoneId.of("UTC"));
        }
        return Clock.systemDefaultZone();
    }

    /**
     * Flyway runs the SQL files in db/migration once, when the database is empty. The demo
     * data (V2) writes its dates as "the seed date minus N days". This fills in the seed date:
     * today, as the Clock sees it.
     */
    @Bean
    FlywayConfigurationCustomizer seedDate(Clock clock) {
        return configuration -> configuration.placeholders(
                java.util.Map.of("seed_date", java.time.LocalDate.now(clock).toString()));
    }
}
