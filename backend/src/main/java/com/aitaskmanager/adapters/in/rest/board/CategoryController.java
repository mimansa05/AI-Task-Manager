package com.aitaskmanager.adapters.in.rest.board;

import com.aitaskmanager.application.board.BoardService;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.domain.board.Category;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-scoped REST controller for managing personal task categories.
 */
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final BoardService boardService;
    private final CurrentUserProvider currentUserProvider;

    public CategoryController(BoardService boardService, CurrentUserProvider currentUserProvider) {
        this.boardService = boardService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> listCategories() {
        UUID ownerId = currentUserProvider.requireUserId();
        List<CategoryResponse> items = boardService.listCategories(ownerId).stream()
                .map(CategoryController::toResponse)
                .toList();
        return ResponseEntity.ok(items);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<CategoryResponse> createCategory(@Valid @RequestBody CategoryRequest request) {
        UUID ownerId = currentUserProvider.requireUserId();
        Category created = boardService.createCategory(ownerId, request.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
    }

    @PatchMapping("/{categoryId}")
    @Transactional
    public ResponseEntity<CategoryResponse> updateCategory(
            @PathVariable UUID categoryId,
            @Valid @RequestBody CategoryRequest request) {
        UUID ownerId = currentUserProvider.requireUserId();
        Category updated = boardService.renameCategory(ownerId, categoryId, request.name());
        return ResponseEntity.ok(toResponse(updated));
    }

    @DeleteMapping("/{categoryId}")
    @Transactional
    public ResponseEntity<Void> deleteCategory(@PathVariable UUID categoryId) {
        UUID ownerId = currentUserProvider.requireUserId();
        boardService.deleteCategory(ownerId, categoryId);
        return ResponseEntity.noContent().build();
    }

    public static CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.id(), category.name(), category.createdAt(), category.updatedAt());
    }

    public record CategoryRequest(@NotBlank @Size(max = 60) String name) {
    }

    public record CategoryResponse(UUID id, String name, Instant createdAt, Instant updatedAt) {
    }
}
