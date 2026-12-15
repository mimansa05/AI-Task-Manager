package com.aitaskmanager.adapters.in.rest.task;

import com.aitaskmanager.application.task.CategoryOwnershipValidator;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-scoped REST controller for personal task CRUD and filtering.
 */
@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService taskService;
    private final CurrentUserProvider currentUserProvider;
    private final CategoryOwnershipValidator categoryValidator;
    private final Clock clock;

    public TaskController(
            TaskService taskService,
            CurrentUserProvider currentUserProvider,
            ObjectProvider<CategoryOwnershipValidator> categoryValidatorProvider,
            Clock clock) {
        this.taskService = taskService;
        this.currentUserProvider = currentUserProvider;
        this.categoryValidator = categoryValidatorProvider.getIfAvailable();
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<TaskPageResponse> listTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Boolean uncategorized,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        UUID ownerId = currentUserProvider.requireUserId();
        TaskRepositoryPort.TaskPage result = taskService.list(
                ownerId, status, priority, categoryId, uncategorized, overdue, q, page, size);
        Instant now = clock.instant();
        List<TaskResponse> items = result.items().stream()
                .map(task -> toResponse(task, now))
                .toList();
        return ResponseEntity.ok(new TaskPageResponse(
                items, result.page(), result.size(), result.totalElements(), result.totalPages()));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<TaskResponse> createTask(@Valid @RequestBody CreateTaskRequest request) {
        UUID ownerId = currentUserProvider.requireUserId();
        Task created = taskService.create(ownerId, new TaskService.CreateTaskCommand(
                request.title(),
                request.details(),
                request.dueAt(),
                request.dueTimeZone(),
                request.priority(),
                request.status(),
                request.categoryId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created, clock.instant()));
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID taskId) {
        UUID ownerId = currentUserProvider.requireUserId();
        Task task = taskService.getById(ownerId, taskId);
        return ResponseEntity.ok(toResponse(task, clock.instant()));
    }

    @PatchMapping("/{taskId}")
    @Transactional
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskRequest request) {
        UUID ownerId = currentUserProvider.requireUserId();
        Task updated = taskService.update(ownerId, taskId, new TaskService.UpdateTaskCommand(
                request.version(),
                request.title(),
                request.details(),
                Boolean.TRUE.equals(request.clearDetails()),
                request.dueAt(),
                Boolean.TRUE.equals(request.clearDueAt()),
                request.dueTimeZone(),
                request.priority(),
                request.status(),
                request.categoryId(),
                Boolean.TRUE.equals(request.clearCategory())));
        return ResponseEntity.ok(toResponse(updated, clock.instant()));
    }

    @DeleteMapping("/{taskId}")
    @Transactional
    public ResponseEntity<Void> deleteTask(@PathVariable UUID taskId) {
        UUID ownerId = currentUserProvider.requireUserId();
        taskService.delete(ownerId, taskId);
        return ResponseEntity.noContent().build();
    }

    public TaskResponse toResponse(Task task, Instant now) {
        String categoryName = task.categoryId() != null && categoryValidator != null
                ? categoryValidator.resolveCategoryName(task.ownerId(), task.categoryId())
                : null;
        return new TaskResponse(
                task.id(),
                task.categoryId(),
                categoryName,
                task.title(),
                task.details(),
                task.dueAt(),
                task.dueTimeZone(),
                task.priority(),
                task.status(),
                task.isOverdueAt(now),
                task.completedAt(),
                task.createdAt(),
                task.updatedAt(),
                task.version());
    }

    public record CreateTaskRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String details,
            Instant dueAt,
            @Size(max = 64) String dueTimeZone,
            TaskPriority priority,
            TaskStatus status,
            UUID categoryId) {
    }

    public record UpdateTaskRequest(
            @NotNull Integer version,
            @Size(min = 1, max = 200) String title,
            @Size(max = 5000) String details,
            Boolean clearDetails,
            Instant dueAt,
            Boolean clearDueAt,
            @Size(max = 64) String dueTimeZone,
            TaskPriority priority,
            TaskStatus status,
            UUID categoryId,
            Boolean clearCategory) {
    }

    public record TaskResponse(
            UUID id,
            UUID categoryId,
            String categoryName,
            String title,
            String details,
            Instant dueAt,
            String dueTimeZone,
            TaskPriority priority,
            TaskStatus status,
            boolean overdue,
            Instant completedAt,
            Instant createdAt,
            Instant updatedAt,
            int version) {
    }

    public record TaskPageResponse(
            List<TaskResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }
}
