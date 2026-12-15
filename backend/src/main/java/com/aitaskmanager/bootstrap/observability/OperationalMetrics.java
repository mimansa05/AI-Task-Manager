package com.aitaskmanager.bootstrap.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Records non-sensitive operational signals for reminder lag, email failures, and AI dependency errors.
 * Never logs or tags task content, user emails, tokens, or provider payloads.
 */
@Component
public class OperationalMetrics {

    private final MeterRegistry registry;
    private final Timer reminderDispatchLag;
    private final Counter remindersDispatched;

    public OperationalMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.reminderDispatchLag = Timer.builder("atm.reminders.lag")
                .description("Delay between scheduled reminder time and processing")
                .register(registry);
        this.remindersDispatched = Counter.builder("atm.reminders.dispatched")
                .description("Count of eligible reminders processed")
                .register(registry);
    }

    public void recordReminderDispatched(Duration lag) {
        remindersDispatched.increment();
        reminderDispatchLag.record(lag.isNegative() ? Duration.ZERO : lag);
    }

    public void recordEmailFailure(String sanitizedErrorCode) {
        Counter.builder("atm.email.failures")
                .tag("code", sanitizeTag(sanitizedErrorCode))
                .register(registry)
                .increment();
    }

    public void recordAiDependencyError(String sanitizedErrorCode) {
        Counter.builder("atm.ai.errors")
                .tag("code", sanitizeTag(sanitizedErrorCode))
                .register(registry)
                .increment();
    }

    private String sanitizeTag(String raw) {
        if (raw == null || raw.isBlank()) {
            return "UNKNOWN";
        }
        return raw.replaceAll("[^A-Za-z0-9_\\-]", "_");
    }
}
