package com.nourish.web;

import java.time.Duration;
import java.util.function.LongSupplier;

/**
 * Allows at most "limit" calls in each time window (a "fixed window" limiter).
 *
 * The time source is passed in, so a test can move time forward without waiting. The app
 * passes System::nanoTime. It does not use the app's Clock, which can be pinned to one date.
 */
public class RateLimiter {

    private final int limit;
    private final long windowNanos;
    private final LongSupplier nanoTime;

    private long windowStart;
    private int count;

    public RateLimiter(int limit, Duration window, LongSupplier nanoTime) {
        this.limit = limit;
        this.windowNanos = window.toNanos();
        this.nanoTime = nanoTime;
        this.windowStart = nanoTime.getAsLong();
    }

    // synchronized: one thread at a time, so two requests cannot both take the last place.
    public synchronized boolean tryAcquire() {
        long now = nanoTime.getAsLong();
        // Subtract, never compare two nanoTime values directly: only differences mean anything.
        if (now - windowStart >= windowNanos) {
            windowStart = now;
            count = 0;
        }
        if (count >= limit) {
            return false;
        }
        count++;
        return true;
    }
}
