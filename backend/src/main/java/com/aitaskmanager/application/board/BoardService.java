package com.aitaskmanager.application.board;

import com.aitaskmanager.application.task.CategoryOwnershipValidator;
import com.aitaskmanager.application.task.TaskLifecycleObserver;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import com.aitaskmanager.domain.board.Category;
import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates owner-scoped categories, fixed Kanban status grouping, and status event history.
 */
public class BoardService implements CategoryOwnershipValidator, TaskLifecycleObserver {

    public static final int MAX_CATEGORY_NAME_LENGTH = 60;

    private final CategoryRepositoryPort categoryRepository;
    private final TaskRepositoryPort taskRepository;
    private final TaskCategoryClearPort taskCategoryClearPort;
    private final TaskStatusEventRepositoryPort statusEventRepository;
    private final Clock clock;
    private TaskService taskService;

    public BoardService(
            CategoryRepositoryPort categoryRepository,
            TaskRepositoryPort taskRepository,
            TaskStatusEventRepositoryPort statusEventRepository,
            Clock clock) {
        this(categoryRepository, taskRepository,
                taskRepository instanceof TaskCategoryClearPort clear ? clear : null,
                statusEventRepository, clock);
    }

    public BoardService(
            CategoryRepositoryPort categoryRepository,
            TaskRepositoryPort taskRepository,
            TaskCategoryClearPort taskCategoryClearPort,
            TaskStatusEventRepositoryPort statusEventRepository,
            Clock clock) {
        this.categoryRepository = categoryRepository;
        this.taskRepository = taskRepository;
        this.taskCategoryClearPort = taskCategoryClearPort;
        this.statusEventRepository = statusEventRepository;
        this.clock = clock;
    }

    public void attachTaskService(TaskService taskService) {
        this.taskService = taskService;
    }

    public List<Category> listCategories(UUID ownerId) {
        return categoryRepository.findAllByOwner(ownerId);
    }

    public Category createCategory(UUID ownerId, String rawName) {
        String name = normalizeAndValidateName(rawName);
        String normalized = Category.normalizeName(name);
        if (categoryRepository.findByOwnerAndNormalizedName(ownerId, normalized).isPresent()) {
            throw DomainException.conflict("CATEGORY_ALREADY_EXISTS", "A category with that name already exists.");
        }
        Instant now = clock.instant();
        return categoryRepository.save(new Category(
                UUID.randomUUID(), ownerId, name, normalized, now, now));
    }

    public Category renameCategory(UUID ownerId, UUID categoryId, String rawName) {
        Category existing = categoryRepository.findByIdAndOwnerId(categoryId, ownerId)
                .orElseThrow(() -> DomainException.notFound("CATEGORY_NOT_FOUND", "Category not found."));
        String name = normalizeAndValidateName(rawName);
        String normalized = Category.normalizeName(name);
        categoryRepository.findByOwnerAndNormalizedName(ownerId, normalized)
                .filter(other -> !other.id().equals(categoryId))
                .ifPresent(other -> {
                    throw DomainException.conflict(
                            "CATEGORY_ALREADY_EXISTS", "A category with that name already exists.");
                });
        return categoryRepository.save(new Category(
                existing.id(),
                existing.ownerId(),
                name,
                normalized,
                existing.createdAt(),
                clock.instant()));
    }

    public void deleteCategory(UUID ownerId, UUID categoryId) {
        if (categoryRepository.findByIdAndOwnerId(categoryId, ownerId).isEmpty()) {
            throw DomainException.notFound("CATEGORY_NOT_FOUND", "Category not found.");
        }
        if (taskCategoryClearPort != null) {
            taskCategoryClearPort.clearCategoryFromTasks(ownerId, categoryId);
        }
        categoryRepository.deleteByIdAndOwnerId(categoryId, ownerId);
    }

    public BoardView getBoard(UUID ownerId, UUID categoryId, TaskPriority priority) {
        if (categoryId != null) {
            verifyCategoryOwned(ownerId, categoryId);
        }
        TaskRepositoryPort.TaskFilter filter = new TaskRepositoryPort.TaskFilter(
                null, priority, categoryId, null, null, clock.instant(), null);
        List<Task> tasks = taskRepository.findAllByOwner(ownerId, filter, 0, 500).items();
        List<Category> categories = categoryRepository.findAllByOwner(ownerId);
        return new BoardView(
                tasks.stream().filter(t -> t.status() == TaskStatus.TO_DO).toList(),
                tasks.stream().filter(t -> t.status() == TaskStatus.IN_PROGRESS).toList(),
                tasks.stream().filter(t -> t.status() == TaskStatus.DONE).toList(),
                categories);
    }

    public Task moveTaskStatus(UUID ownerId, UUID taskId, TaskStatus nextStatus, int version) {
        if (nextStatus == null) {
            throw DomainException.validation("VALIDATION_ERROR", "Target status is required.");
        }
        if (taskService == null) {
            throw new IllegalStateException("TaskService is not wired into BoardService.");
        }
        return taskService.update(ownerId, taskId, new TaskService.UpdateTaskCommand(
                version, null, null, false, null, false, null, null, nextStatus, null, false));
    }

    @Override
    public void verifyCategoryOwned(UUID ownerId, UUID categoryId) {
        if (categoryRepository.findByIdAndOwnerId(categoryId, ownerId).isEmpty()) {
            throw DomainException.notFound("CATEGORY_NOT_FOUND", "Category not found.");
        }
    }

    @Override
    public String resolveCategoryName(UUID ownerId, UUID categoryId) {
        return categoryRepository.findByIdAndOwnerId(categoryId, ownerId)
                .map(Category::name)
                .orElse(null);
    }

    @Override
    public void onTaskCreated(Task created) {
        // Status event is recorded via onTaskStatusChanged
    }

    @Override
    public void onTaskUpdated(Task previous, Task updated) {
        // Status transitions are recorded via onTaskStatusChanged
    }

    @Override
    public void onTaskStatusChanged(UUID ownerId, UUID taskId, TaskStatus fromStatus, TaskStatus toStatus) {
        statusEventRepository.save(new TaskStatusEvent(
                UUID.randomUUID(),
                ownerId,
                taskId,
                fromStatus,
                toStatus,
                clock.instant()));
    }

    @Override
    public void onTaskDeleted(UUID ownerId, UUID taskId) {
        // Cascade FK removes status events on permanent task deletion
    }

    private String normalizeAndValidateName(String rawName) {
        String trimmed = rawName == null ? "" : rawName.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_CATEGORY_NAME_LENGTH) {
            throw DomainException.validation(
                    "VALIDATION_ERROR",
                    "Category name must be between 1 and 60 characters.",
                    Map.of("name", "Category name is required and must be at most 60 characters."));
        }
        return trimmed;
    }

    public record BoardView(
            List<Task> toDo,
            List<Task> inProgress,
            List<Task> done,
            List<Category> categories) {
    }
}
