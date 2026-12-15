package com.aitaskmanager.domain.reminder;

import java.time.Instant;
import java.util.UUID;

/**
 * Scheduled deadline reminder tied to a specific task and deadline generation.
 */
public record ReminderSchedule(
        UUID id,
        UUID ownerId,
        UUID taskId,
        int deadlineGeneration,
        ReminderKind kind,
        Instant scheduledAt,
        ReminderState state,
        Instant leaseUntil,
        int attemptCount,
        String lastErrorCode,
        Instant createdAt) {
}
