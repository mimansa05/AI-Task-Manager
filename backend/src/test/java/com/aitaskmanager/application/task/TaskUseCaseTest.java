package com.aitaskmanager.application.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.common.ErrorCategory;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TaskUseCaseTest {

    private Clock clock;
    private InMemoryTaskRepository taskRepo;
    private TaskService taskService;
    private UUID ownerA;
    private UUID ownerB;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
        taskRepo = new InMemoryTaskRepository();
        taskService = new TaskService(taskRepo, clock);
        ownerA = UUID.randomUUID();
        ownerB = UUID.randomUUID();
    }

    @Test
    void createsTaskWithDefaultToDoAndMediumPriorityAndDetectsPastDeadlineOverdue() {
        Instant pastDue = Instant.parse("2026-12-14T12:00:00Z");
        Task created = taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "  Submit quarterly report  ",
                "Include metrics",
                pastDue,
                "UTC",
                null,
                null,
                null));

        assertThat(created.title()).isEqualTo("Submit quarterly report");
        assertThat(created.status()).isEqualTo(TaskStatus.TO_DO);
        assertThat(created.priority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(created.isOverdueAt(clock.instant())).isTrue();
    }

    @Test
    void rejectsBlankOrOverlongTitle() {
        assertThatThrownBy(() -> taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "   ", null, null, null, TaskPriority.HIGH, TaskStatus.TO_DO, null)))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.VALIDATION);

        assertThatThrownBy(() -> taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "x".repeat(201), null, null, null, TaskPriority.HIGH, TaskStatus.TO_DO, null)))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.VALIDATION);
    }

    @Test
    void isolatesTasksByOwnerAndEnforcesOptimisticVersion() {
        Task created = taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "Owner A task", null, null, null, TaskPriority.HIGH, TaskStatus.TO_DO, null));

        assertThatThrownBy(() -> taskService.getById(ownerB, created.id()))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.NOT_FOUND);

        Task updated = taskService.update(ownerA, created.id(), new TaskService.UpdateTaskCommand(
                created.version(), "Owner A updated", null, false, null, false, null,
                TaskPriority.LOW, TaskStatus.DONE, null, false));
        assertThat(updated.completedAt()).isNotNull();
        assertThat(updated.isOverdueAt(clock.instant())).isFalse();
        assertThat(updated.version()).isEqualTo(created.version() + 1);

        assertThatThrownBy(() -> taskService.update(ownerA, created.id(), new TaskService.UpdateTaskCommand(
                created.version(), "Stale edit", null, false, null, false, null,
                null, null, null, false)))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.CONFLICT);

        taskService.delete(ownerA, created.id());
        assertThat(taskRepo.findByIdAndOwnerId(created.id(), ownerA)).isEmpty();
    }

    static final class InMemoryTaskRepository implements TaskRepositoryPort {
        final Map<UUID, Task> store = new HashMap<>();

        @Override
        public Task save(Task task) {
            Task next = new Task(
                    task.id(),
                    task.ownerId(),
                    task.categoryId(),
                    task.title(),
                    task.details(),
                    task.dueAt(),
                    task.dueTimeZone(),
                    task.priority(),
                    task.status(),
                    task.completedAt(),
                    task.createdAt(),
                    task.updatedAt(),
                    task.version() + (store.containsKey(task.id()) ? 1 : 0));
            store.put(next.id(), next);
            return next;
        }

        @Override
        public Optional<Task> findByIdAndOwnerId(UUID taskId, UUID ownerId) {
            return Optional.ofNullable(store.get(taskId)).filter(t -> t.ownerId().equals(ownerId));
        }

        @Override
        public TaskPage findAllByOwner(UUID ownerId, TaskFilter filter, int page, int size) {
            List<Task> all = store.values().stream()
                    .filter(t -> t.ownerId().equals(ownerId))
                    .toList();
            return new TaskPage(all, page, size, all.size(), 1);
        }

        @Override
        public boolean deleteByIdAndOwnerId(UUID taskId, UUID ownerId) {
            Task existing = store.get(taskId);
            if (existing == null || !existing.ownerId().equals(ownerId)) {
                return false;
            }
            store.remove(taskId);
            return true;
        }
    }
}
