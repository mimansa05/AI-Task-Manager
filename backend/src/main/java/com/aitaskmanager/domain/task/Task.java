package com.aitaskmanager.domain.task;

import java.time.Instant;
import java.util.UUID;

/**
 * Core personal task entity scoped strictly to a single owner.
 */
public record Task(
        UUID id,
        UUID ownerId,
        UUID categoryId,
        String title,
        String details,
        Instant dueAt,
        String dueTimeZone,
        TaskPriority priority,
        TaskStatus status,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public boolean isOverdueAt(Instant now) {
        return status != TaskStatus.DONE && dueAt != null && dueAt.isBefore(now);
    }
}
