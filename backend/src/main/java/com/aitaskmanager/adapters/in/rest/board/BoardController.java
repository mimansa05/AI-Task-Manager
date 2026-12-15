package com.aitaskmanager.adapters.in.rest.board;

import com.aitaskmanager.adapters.in.rest.board.CategoryController.CategoryResponse;
import com.aitaskmanager.adapters.in.rest.task.TaskController;
import com.aitaskmanager.adapters.in.rest.task.TaskController.TaskResponse;
import com.aitaskmanager.application.board.BoardService;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-scoped Kanban board and status-transition endpoints.
 */
@RestController
@RequestMapping("/api/v1")
public class BoardController {

    private final BoardService boardService;
    private final TaskController taskController;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public BoardController(
            BoardService boardService,
            TaskController taskController,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.boardService = boardService;
        this.taskController = taskController;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @GetMapping("/board")
    public ResponseEntity<BoardResponse> getBoard(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) TaskPriority priority) {
        UUID ownerId = currentUserProvider.requireUserId();
        BoardService.BoardView view = boardService.getBoard(ownerId, categoryId, priority);
        Instant now = clock.instant();
        BoardColumns columns = new BoardColumns(
                view.toDo().stream().map(t -> taskController.toResponse(t, now)).toList(),
                view.inProgress().stream().map(t -> taskController.toResponse(t, now)).toList(),
                view.done().stream().map(t -> taskController.toResponse(t, now)).toList());
        List<CategoryResponse> categories = view.categories().stream()
                .map(CategoryController::toResponse)
                .toList();
        return ResponseEntity.ok(new BoardResponse(columns, categories));
    }

    @PatchMapping("/tasks/{taskId}/status")
    @Transactional
    public ResponseEntity<TaskResponse> moveTaskStatus(
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskStatusRequest request) {
        UUID ownerId = currentUserProvider.requireUserId();
        Task updated = boardService.moveTaskStatus(ownerId, taskId, request.status(), request.version());
        return ResponseEntity.ok(taskController.toResponse(updated, clock.instant()));
    }

    public record UpdateTaskStatusRequest(@NotNull TaskStatus status, @NotNull Integer version) {
    }

    public record BoardColumns(
            List<TaskResponse> TO_DO,
            List<TaskResponse> IN_PROGRESS,
            List<TaskResponse> DONE) {
    }

    public record BoardResponse(BoardColumns columns, List<CategoryResponse> categories) {
    }
}
