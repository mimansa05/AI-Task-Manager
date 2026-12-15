package com.aitaskmanager.application.task;

import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for owner-scoped personal tasks.
 */
public interface TaskRepositoryPort {

    Task save(Task task);

    Optional<Task> findByIdAndOwnerId(UUID taskId, UUID ownerId);

    TaskPage findAllByOwner(UUID ownerId, TaskFilter filter, int page, int size);

    boolean deleteByIdAndOwnerId(UUID taskId, UUID ownerId);

    record TaskFilter(
            TaskStatus status,
            TaskPriority priority,
            UUID categoryId,
            Boolean uncategorized,
            Boolean overdue,
            Instant now,
            String searchQuery) {
    }

    record TaskPage(
            List<Task> items,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }
}
