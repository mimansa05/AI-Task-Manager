package com.aitaskmanager.domain.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional email outbox record storing encrypted template payload until delivered.
 */
public record EmailOutbox(
        UUID id,
        UUID ownerId,
        UUID taskId,
        EmailMessageType messageType,
        String dedupeKey,
        byte[] protectedPayload,
        OutboxState state,
        int attemptCount,
        Instant nextAttemptAt,
        Instant sentAt,
        String lastErrorCode,
        Instant createdAt) {
}
