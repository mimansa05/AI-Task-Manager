package com.aitaskmanager.domain.board;

import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Minimal task status transition record supporting completion analytics.
 */
public record TaskStatusEvent(
        UUID id,
        UUID ownerId,
        UUID taskId,
        TaskStatus fromStatus,
        TaskStatus toStatus,
        Instant changedAt) {
}
