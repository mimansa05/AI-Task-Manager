package com.aitaskmanager.adapters.out.email;

import com.aitaskmanager.application.auth.EmailGateway;
import com.aitaskmanager.application.auth.EmailGateway.EmailDispatchCommand;
import com.aitaskmanager.application.auth.EmailOutboxRepositoryPort;
import com.aitaskmanager.application.auth.OutboxPayloadCryptoPort;
import com.aitaskmanager.bootstrap.observability.OperationalMetrics;
import com.aitaskmanager.domain.auth.EmailOutbox;
import com.aitaskmanager.domain.auth.OutboxState;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Claims due transactional email outbox entries, sends via EmailGateway, purges payloads, and retries boundedly.
 */
@Component
public class EmailOutboxDispatcher {

    private static final Logger LOG = LoggerFactory.getLogger(EmailOutboxDispatcher.class);

    private final EmailOutboxRepositoryPort outboxRepository;
    private final OutboxPayloadCryptoPort payloadCrypto;
    private final EmailGateway emailGateway;
    private final Clock clock;
    private final int maxAttempts;
    private final Duration initialBackoff;
    private final OperationalMetrics metrics;

    @Value("${app.reminders.worker-enabled:true}")
    private boolean workerEnabled = true;

    public EmailOutboxDispatcher(
            EmailOutboxRepositoryPort outboxRepository,
            OutboxPayloadCryptoPort payloadCrypto,
            EmailGateway emailGateway,
            Clock clock,
            int maxAttempts,
            Duration initialBackoff) {
        this(outboxRepository, payloadCrypto, emailGateway, clock, maxAttempts, initialBackoff, null);
    }

    @Autowired
    public EmailOutboxDispatcher(
            EmailOutboxRepositoryPort outboxRepository,
            OutboxPayloadCryptoPort payloadCrypto,
            EmailGateway emailGateway,
            Clock clock,
            @Value("${app.email.max-attempts:5}") int maxAttempts,
            @Value("${app.email.initial-backoff:PT1M}") Duration initialBackoff,
            ObjectProvider<OperationalMetrics> metricsProvider) {
        this.outboxRepository = outboxRepository;
        this.payloadCrypto = payloadCrypto;
        this.emailGateway = emailGateway;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.initialBackoff = initialBackoff;
        this.metrics = metricsProvider == null ? null : metricsProvider.getIfAvailable();
    }

    @Scheduled(fixedDelayString = "${app.reminders.poll-interval-ms:30000}")
    public void scheduledDispatch() {
        if (!workerEnabled) {
            return;
        }
        dispatchPending();
    }

    public int dispatchPending() {
        return dispatchPendingAt(clock.instant());
    }

    public int dispatchPendingAt(Instant now) {
        List<EmailOutbox> claimed = outboxRepository.claimDueEntries(now, 50);
        int sentCount = 0;
        for (EmailOutbox entry : claimed) {
            if (dispatchSingle(entry, now)) {
                sentCount++;
            }
        }
        return sentCount;
    }

    private boolean dispatchSingle(EmailOutbox entry, Instant now) {
        if (entry.protectedPayload() == null) {
            markFailed(entry, "MISSING_PAYLOAD");
            return false;
        }
        try {
            String plaintext = payloadCrypto.decrypt(entry.protectedPayload());
            String[] parts = plaintext.split("\n", 3);
            if (parts.length < 3) {
                markFailed(entry, "MALFORMED_PAYLOAD");
                return false;
            }
            emailGateway.send(new EmailDispatchCommand(parts[0], entry.messageType(), parts[1], parts[2]));
            outboxRepository.save(new EmailOutbox(
                    entry.id(),
                    entry.ownerId(),
                    entry.taskId(),
                    entry.messageType(),
                    entry.dedupeKey(),
                    null, // Purge encrypted token/reminder payload once handed off to provider
                    OutboxState.SENT,
                    entry.attemptCount() + 1,
                    entry.nextAttemptAt(),
                    now,
                    null,
                    entry.createdAt()));
            return true;
        } catch (EmailGateway.EmailDeliveryException ex) {
            if (metrics != null) {
                metrics.recordEmailFailure(ex.getErrorCode());
            }
            int attempts = entry.attemptCount() + 1;
            boolean exhausted = !ex.isRetryable() || attempts >= maxAttempts;
            OutboxState nextState = exhausted ? OutboxState.FAILED : OutboxState.PENDING;
            Duration backoff = initialBackoff.multipliedBy(1L << Math.min(attempts - 1, 5));
            LOG.warn("Outbox delivery failed outboxId={} messageType={} code={} attempts={} nextState={}",
                    entry.id(), entry.messageType(), ex.getErrorCode(), attempts, nextState);
            outboxRepository.save(new EmailOutbox(
                    entry.id(),
                    entry.ownerId(),
                    entry.taskId(),
                    entry.messageType(),
                    entry.dedupeKey(),
                    exhausted ? null : entry.protectedPayload(),
                    nextState,
                    attempts,
                    now.plus(backoff),
                    null,
                    ex.getErrorCode(),
                    entry.createdAt()));
            return false;
        }
    }

    private void markFailed(EmailOutbox entry, String errorCode) {
        outboxRepository.save(new EmailOutbox(
                entry.id(),
                entry.ownerId(),
                entry.taskId(),
                entry.messageType(),
                entry.dedupeKey(),
                null,
                OutboxState.FAILED,
                entry.attemptCount() + 1,
                entry.nextAttemptAt(),
                null,
                errorCode,
                entry.createdAt()));
    }
}
