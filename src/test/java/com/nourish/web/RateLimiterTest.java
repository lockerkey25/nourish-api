package com.nourish.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** No Spring here: the "time" is a number the test moves forward by hand. */
class RateLimiterTest {

    @Test
    void blocksAfterTheLimitAndRecoversLater() {
        var now = new AtomicLong();
        var limiter = new RateLimiter(2, Duration.ofMinutes(1), now::get);

        assertThat(limiter.tryAcquire()).isTrue();
        assertThat(limiter.tryAcquire()).isTrue();
        assertThat(limiter.tryAcquire()).isFalse();

        now.addAndGet(Duration.ofMinutes(1).toNanos() - 1);
        assertThat(limiter.tryAcquire()).isFalse(); // one nanosecond too early

        now.addAndGet(1);
        assertThat(limiter.tryAcquire()).isTrue();
    }
}
