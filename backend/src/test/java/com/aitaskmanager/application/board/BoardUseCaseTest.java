package com.aitaskmanager.application.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import com.aitaskmanager.domain.board.Category;
import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.common.ErrorCategory;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BoardUseCaseTest {

    private Clock clock;
    private InMemoryCategoryRepo categoryRepo;
    private InMemoryStatusEventRepo statusEventRepo;
    private InMemoryTaskRepo taskRepo;
    private BoardService boardService;
    private TaskService taskService;
    private UUID ownerA;
    private UUID ownerB;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-15T14:00:00Z"), ZoneOffset.UTC);
        categoryRepo = new InMemoryCategoryRepo();
        statusEventRepo = new InMemoryStatusEventRepo();
        taskRepo = new InMemoryTaskRepo();
        boardService = new BoardService(categoryRepo, taskRepo, statusEventRepo, clock);
        taskService = new TaskService(taskRepo, clock, boardService, List.of(boardService));
        boardService.attachTaskService(taskService);
        ownerA = UUID.randomUUID();
        ownerB = UUID.randomUUID();
    }

    @Test
    void enforcesCaseInsensitiveCategoryUniquenessPerOwnerAndUncategorizesOnDelete() {
        Category work = boardService.createCategory(ownerA, "  Work ");
        assertThat(work.name()).isEqualTo("Work");

        assertThatThrownBy(() -> boardService.createCategory(ownerA, "work"))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.CONFLICT);

        Category otherOwnerWork = boardService.createCategory(ownerB, "Work");
        assertThat(otherOwnerWork.ownerId()).isEqualTo(ownerB);

        Task task = taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "Prepare deck", null, null, null, TaskPriority.MEDIUM, TaskStatus.TO_DO, work.id()));
        assertThat(task.categoryId()).isEqualTo(work.id());

        boardService.deleteCategory(ownerA, work.id());
        Task afterDelete = taskService.getById(ownerA, task.id());
        assertThat(afterDelete.categoryId()).isNull();
    }

    @Test
    void movesTasksAcrossFixedStatusesAndRecordsCompletionEvents() {
        Task task = taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "Ship MVP", null, null, null, TaskPriority.HIGH, TaskStatus.TO_DO, null));

        Task inProgress = boardService.moveTaskStatus(ownerA, task.id(), TaskStatus.IN_PROGRESS, task.version());
        assertThat(inProgress.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(inProgress.completedAt()).isNull();

        Task done = boardService.moveTaskStatus(ownerA, task.id(), TaskStatus.DONE, inProgress.version());
        assertThat(done.status()).isEqualTo(TaskStatus.DONE);
        assertThat(done.completedAt()).isNotNull();

        BoardService.BoardView board = boardService.getBoard(ownerA, null, null);
        assertThat(board.toDo()).isEmpty();
        assertThat(board.inProgress()).isEmpty();
        assertThat(board.done()).extracting(Task::id).containsExactly(task.id());
        assertThat(statusEventRepo.events).hasSize(3);
    }

    static final class InMemoryCategoryRepo implements CategoryRepositoryPort {
        final Map<UUID, Category> store = new HashMap<>();

        @Override
        public Category save(Category category) {
            store.put(category.id(), category);
            return category;
        }

        @Override
        public Optional<Category> findByIdAndOwnerId(UUID categoryId, UUID ownerId) {
            return Optional.ofNullable(store.get(categoryId)).filter(c -> c.ownerId().equals(ownerId));
        }

        @Override
        public Optional<Category> findByOwnerAndNormalizedName(UUID ownerId, String normalizedName) {
            return store.values().stream()
                    .filter(c -> c.ownerId().equals(ownerId) && c.normalizedName().equals(normalizedName))
                    .findFirst();
        }

        @Override
        public List<Category> findAllByOwner(UUID ownerId) {
            return store.values().stream().filter(c -> c.ownerId().equals(ownerId)).toList();
        }

        @Override
        public boolean deleteByIdAndOwnerId(UUID categoryId, UUID ownerId) {
            Category existing = store.get(categoryId);
            if (existing == null || !existing.ownerId().equals(ownerId)) {
                return false;
            }
            store.remove(categoryId);
            return true;
        }
    }

    static final class InMemoryStatusEventRepo implements TaskStatusEventRepositoryPort {
        final List<TaskStatusEvent> events = new ArrayList<>();

        @Override
        public TaskStatusEvent save(TaskStatusEvent event) {
            events.add(event);
            return event;
        }

        @Override
        public List<TaskStatusEvent> findByOwnerAndChangedAtBetween(UUID ownerId, Instant from, Instant to) {
            return events.stream()
                    .filter(e -> e.ownerId().equals(ownerId)
                            && !e.changedAt().isBefore(from)
                            && !e.changedAt().isAfter(to))
                    .toList();
        }
    }

    static final class InMemoryTaskRepo implements TaskRepositoryPort, TaskCategoryClearPort {
        final Map<UUID, Task> store = new HashMap<>();

        @Override
        public Task save(Task task) {
            Task next = new Task(
                    task.id(), task.ownerId(), task.categoryId(), task.title(), task.details(),
                    task.dueAt(), task.dueTimeZone(), task.priority(), task.status(),
                    task.completedAt(), task.createdAt(), task.updatedAt(),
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
            return store.remove(taskId) != null;
        }

        @Override
        public void clearCategoryFromTasks(UUID ownerId, UUID categoryId) {
            store.replaceAll((id, t) -> t.ownerId().equals(ownerId) && categoryId.equals(t.categoryId())
                    ? new Task(t.id(), t.ownerId(), null, t.title(), t.details(), t.dueAt(),
                            t.dueTimeZone(), t.priority(), t.status(), t.completedAt(),
                            t.createdAt(), t.updatedAt(), t.version())
                    : t);
        }
    }
}
