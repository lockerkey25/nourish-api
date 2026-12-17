package com.nourish.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The reset routes erase data and have no login, so they must be OFF unless asked for.
 * ApplicationContextRunner builds a tiny Spring context in a moment, with no database.
 */
class DevRoutesSwitchTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(DevController.class)
            .withBean(JdbcClient.class, () -> Mockito.mock(JdbcClient.class))
            .withBean(Clock.class, Clock::systemUTC);

    @Test
    void offByDefault() {
        runner.run(context -> assertThat(context).doesNotHaveBean(DevController.class));
    }

    @Test
    void offWhenSetToFalse() {
        runner.withPropertyValues("nourish.dev-endpoints=false")
                .run(context -> assertThat(context).doesNotHaveBean(DevController.class));
    }

    @Test
    void onWhenSetToTrue() {
        runner.withPropertyValues("nourish.dev-endpoints=true")
                .run(context -> assertThat(context).hasSingleBean(DevController.class));
    }
}
