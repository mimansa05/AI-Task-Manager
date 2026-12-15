package com.aitaskmanager.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.bootstrap.observability.OperationalMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class OperationalMetricsTest {

    @Test
    void recordsReminderLagEmailFailuresAndAiErrorsWithoutSensitiveTags() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        OperationalMetrics metrics = new OperationalMetrics(registry);

        metrics.recordReminderDispatched(Duration.ofSeconds(12));
        metrics.recordEmailFailure("SMTP_TRANSIENT_FAILURE");
        metrics.recordAiDependencyError("AI_PROVIDER_UNAVAILABLE");

        assertThat(registry.get("atm.reminders.dispatched").counter().count()).isEqualTo(1.0);
        assertThat(registry.get("atm.reminders.lag").timer().count()).isEqualTo(1L);
        assertThat(registry.get("atm.email.failures").tag("code", "SMTP_TRANSIENT_FAILURE").counter().count())
                .isEqualTo(1.0);
        assertThat(registry.get("atm.ai.errors").tag("code", "AI_PROVIDER_UNAVAILABLE").counter().count())
                .isEqualTo(1.0);
    }
}
