package com.nourish.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Runs before a controller method. If the method is marked @RateLimited and this hour's calls
 * are used up, it answers 429 and the method never runs, so the AI is never called.
 *
 * One count is shared by everyone, and it lives in memory: a restart resets it, and two copies
 * of the app would each have their own. Good enough for one server without logins.
 */
@Component
class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter limiter;

    RateLimitInterceptor(@Value("${nourish.ai-limit-per-hour:60}") int perHour) {
        this.limiter = new RateLimiter(perHour, Duration.ofHours(1), System::nanoTime);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method
                && method.hasMethodAnnotation(RateLimited.class)
                && !limiter.tryAcquire()) {
            // ApiExceptionHandler turns this into {"detail": "..."}, which the phone app shows.
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI limit reached, try again later or log intake manually");
        }
        return true; // carry on to the controller
    }
}
