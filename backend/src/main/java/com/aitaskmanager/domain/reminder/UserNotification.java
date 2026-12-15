package com.aitaskmanager.domain.reminder;

import java.time.Instant;
import java.util.UUID;

/**
 * In-app deadline notification delivered to the task owner.
 */
public record UserNotification(
        UUID id,
        UUID ownerId,
        UUID taskId,
        UUID reminderId,
        Instant createdAt,
        Instant readAt) {
}
