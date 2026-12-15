package com.aitaskmanager.application.task;

import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates owner-scoped task creation, retrieval, listing, editing, and deletion.
 */
public class TaskService {

    public static final int MAX_TITLE_LENGTH = 200;
    public static final int MAX_DETAILS_LENGTH = 5000;

    private final TaskRepositoryPort taskRepository;
    private final Clock clock;
    private final CategoryOwnershipValidator categoryValidator;
    private final List<TaskLifecycleObserver> observers;

    public TaskService(TaskRepositoryPort taskRepository, Clock clock) {
        this(taskRepository, clock, null, List.of());
    }

    public TaskService(
            TaskRepositoryPort taskRepository,
            Clock clock,
            CategoryOwnershipValidator categoryValidator,
            List<TaskLifecycleObserver> observers) {
        this.taskRepository = taskRepository;
        this.clock = clock;
        this.categoryValidator = categoryValidator;
        this.observers = observers == null ? List.of() : List.copyOf(observers);
    }

    public Task create(UUID ownerId, CreateTaskCommand command) {
        String title = normalizeTitle(command.title());
        String details = validateDetails(command.details());
        String dueZone = resolveDueZone(command.dueAt(), command.dueTimeZone());
        if (command.categoryId() != null && categoryValidator != null) {
            categoryValidator.verifyCategoryOwned(ownerId, command.categoryId());
        }

        TaskPriority priority = command.priority() == null ? TaskPriority.MEDIUM : command.priority();
        TaskStatus status = command.status() == null ? TaskStatus.TO_DO : command.status();
        Instant now = clock.instant();
        Instant completedAt = status == TaskStatus.DONE ? now : null;

        Task candidate = new Task(
                UUID.randomUUID(),
                ownerId,
                command.categoryId(),
                title,
                details,
                command.dueAt(),
                dueZone,
                priority,
                status,
                completedAt,
                now,
                now,
                0);
        Task saved = taskRepository.save(candidate);
        for (TaskLifecycleObserver observer : observers) {
            observer.onTaskCreated(saved);
            observer.onTaskStatusChanged(ownerId, saved.id(), null, saved.status());
        }
        return saved;
    }

    public Task getById(UUID ownerId, UUID taskId) {
        return taskRepository.findByIdAndOwnerId(taskId, ownerId)
                .orElseThrow(() -> DomainException.notFound("TASK_NOT_FOUND", "Task not found."));
    }

    public TaskRepositoryPort.TaskPage list(
            UUID ownerId,
            TaskStatus status,
            TaskPriority priority,
            UUID categoryId,
            Boolean uncategorized,
            Boolean overdue,
            String query,
            int page,
            int size) {
        int clampedPage = Math.max(0, page);
        int clampedSize = Math.min(Math.max(1, size), 100);
        String trimmedQuery = query == null || query.isBlank() ? null : query.trim();
        TaskRepositoryPort.TaskFilter filter = new TaskRepositoryPort.TaskFilter(
                status, priority, categoryId, uncategorized, overdue, clock.instant(), trimmedQuery);
        return taskRepository.findAllByOwner(ownerId, filter, clampedPage, clampedSize);
    }

    public Task update(UUID ownerId, UUID taskId, UpdateTaskCommand command) {
        Task existing = getById(ownerId, taskId);
        if (existing.version() != command.version()) {
            throw DomainException.conflict(
                    "TASK_VERSION_CONFLICT",
                    "This task was modified elsewhere. Reload and try again.");
        }

        String title = command.title() != null ? normalizeTitle(command.title()) : existing.title();
        String details = command.clearDetails()
                ? null
                : (command.details() != null ? validateDetails(command.details()) : existing.details());
        Instant dueAt = command.clearDueAt()
                ? null
                : (command.dueAt() != null ? command.dueAt() : existing.dueAt());
        String dueZone = dueAt == null
                ? null
                : resolveDueZone(dueAt, command.dueTimeZone() != null ? command.dueTimeZone() : existing.dueTimeZone());
        UUID categoryId = command.clearCategory()
                ? null
                : (command.categoryId() != null ? command.categoryId() : existing.categoryId());
        if (categoryId != null && categoryValidator != null) {
            categoryValidator.verifyCategoryOwned(ownerId, categoryId);
        }

        TaskPriority priority = command.priority() != null ? command.priority() : existing.priority();
        TaskStatus status = command.status() != null ? command.status() : existing.status();
        Instant now = clock.instant();
        Instant completedAt = status == TaskStatus.DONE
                ? (existing.status() == TaskStatus.DONE ? existing.completedAt() : now)
                : null;

        Task next = new Task(
                existing.id(),
                existing.ownerId(),
                categoryId,
                title,
                details,
                dueAt,
                dueZone,
                priority,
                status,
                completedAt,
                existing.createdAt(),
                now,
                existing.version());
        Task saved = taskRepository.save(next);
        for (TaskLifecycleObserver observer : observers) {
            observer.onTaskUpdated(existing, saved);
            if (existing.status() != saved.status()) {
                observer.onTaskStatusChanged(ownerId, saved.id(), existing.status(), saved.status());
            }
        }
        return saved;
    }

    public void delete(UUID ownerId, UUID taskId) {
        for (TaskLifecycleObserver observer : observers) {
            observer.onTaskDeleted(ownerId, taskId);
        }
        if (!taskRepository.deleteByIdAndOwnerId(taskId, ownerId)) {
            throw DomainException.notFound("TASK_NOT_FOUND", "Task not found.");
        }
    }

    private String normalizeTitle(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_TITLE_LENGTH) {
            throw DomainException.validation(
                    "VALIDATION_ERROR",
                    "Task title must be between 1 and 200 characters.",
                    Map.of("title", "Title is required and must be at most 200 characters."));
        }
        return trimmed;
    }

    private String validateDetails(String raw) {
        if (raw != null && raw.length() > MAX_DETAILS_LENGTH) {
            throw DomainException.validation(
                    "VALIDATION_ERROR",
                    "Task details exceed maximum length.",
                    Map.of("details", "Details must be at most 5000 characters."));
        }
        return raw;
    }

    private String resolveDueZone(Instant dueAt, String rawZone) {
        if (dueAt == null) {
            return null;
        }
        if (rawZone == null || rawZone.isBlank()) {
            return "UTC";
        }
        String trimmed = rawZone.trim();
        if (trimmed.length() > 64) {
            throw DomainException.validation("VALIDATION_ERROR", "Invalid deadline time zone.",
                    Map.of("dueTimeZone", "Time zone must be at most 64 characters."));
        }
        try {
            return ZoneId.of(trimmed).getId();
        } catch (Exception ex) {
            throw DomainException.validation("VALIDATION_ERROR", "Invalid deadline time zone.",
                    Map.of("dueTimeZone", "Specify a valid IANA time zone."));
        }
    }

    public record CreateTaskCommand(
            String title,
            String details,
            Instant dueAt,
            String dueTimeZone,
            TaskPriority priority,
            TaskStatus status,
            UUID categoryId) {
    }

    public record UpdateTaskCommand(
            int version,
            String title,
            String details,
            boolean clearDetails,
            Instant dueAt,
            boolean clearDueAt,
            String dueTimeZone,
            TaskPriority priority,
            TaskStatus status,
            UUID categoryId,
            boolean clearCategory) {
    }
}
