package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.common.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window in-memory rate limiter for login failures and password-reset requests.
 */
public class InMemoryAuthRateLimiter implements AuthRateLimiterPort {

    private final Clock clock;
    private final int loginMaxAttempts;
    private final Duration loginWindow;
    private final int resetMaxAttempts;
    private final Duration resetWindow;
    private final Map<String, Deque<Instant>> loginFailures = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> resetRequests = new ConcurrentHashMap<>();

    public InMemoryAuthRateLimiter(
            Clock clock,
            int loginMaxAttempts,
            Duration loginWindow,
            int resetMaxAttempts,
            Duration resetWindow) {
        this.clock = clock;
        this.loginMaxAttempts = loginMaxAttempts;
        this.loginWindow = loginWindow;
        this.resetMaxAttempts = resetMaxAttempts;
        this.resetWindow = resetWindow;
    }

    @Override
    public void checkLoginAllowed(String key) {
        if (loginMaxAttempts <= 0) {
            return;
        }
        Deque<Instant> timestamps = loginFailures.get(key);
        if (timestamps == null) {
            return;
        }
        synchronized (timestamps) {
            prune(timestamps, loginWindow);
            if (timestamps.size() >= loginMaxAttempts) {
                throw DomainException.rateLimited(
                        "RATE_LIMIT_EXCEEDED",
                        "Too many sign-in attempts. Please wait before trying again.");
            }
        }
    }

    @Override
    public void recordLoginFailure(String key) {
        if (loginMaxAttempts <= 0) {
            return;
        }
        Deque<Instant> timestamps = loginFailures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            prune(timestamps, loginWindow);
            timestamps.addLast(clock.instant());
        }
    }

    @Override
    public void clearLoginFailures(String key) {
        loginFailures.remove(key);
    }

    @Override
    public void checkResetAllowed(String key) {
        if (resetMaxAttempts <= 0) {
            return;
        }
        Deque<Instant> timestamps = resetRequests.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            prune(timestamps, resetWindow);
            if (timestamps.size() >= resetMaxAttempts) {
                throw DomainException.rateLimited(
                        "RATE_LIMIT_EXCEEDED",
                        "Too many password reset requests. Please wait before trying again.");
            }
            timestamps.addLast(clock.instant());
        }
    }

    private void prune(Deque<Instant> deque, Duration window) {
        Instant cutoff = clock.instant().minus(window);
        while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
            deque.removeFirst();
        }
    }
}
