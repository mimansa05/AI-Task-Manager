package com.aitaskmanager.integration.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.application.board.CategoryRepositoryPort;
import com.aitaskmanager.application.board.TaskStatusEventRepositoryPort;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.board.Category;
import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import com.aitaskmanager.support.IntegrationTestBase;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class BoardRepositoryTest extends IntegrationTestBase {

    @Autowired
    private UserRepositoryPort userRepository;

    @Autowired
    private CategoryRepositoryPort categoryRepository;

    @Autowired
    private TaskRepositoryPort taskRepository;

    @Autowired
    private TaskStatusEventRepositoryPort statusEventRepository;

    @Test
    void enforcesSameOwnerCategoryFkAndPreservesTasksOnCategoryDelete() {
        Instant now = Instant.now();
        UUID ownerA = UUID.randomUUID();
        UUID ownerB = UUID.randomUUID();
        userRepository.save(new User(ownerA, "cat-a-" + ownerA + "@example.com",
                "cat-a-" + ownerA + "@example.com", "hash", now, "UTC", now, now));
        userRepository.save(new User(ownerB, "cat-b-" + ownerB + "@example.com",
                "cat-b-" + ownerB + "@example.com", "hash", now, "UTC", now, now));

        Category catA = categoryRepository.save(new Category(
                UUID.randomUUID(), ownerA, "Work", "work", now, now));

        assertThatThrownBy(() -> taskRepository.save(new Task(
                UUID.randomUUID(), ownerB, catA.id(), "Cross owner", null, null, null,
                TaskPriority.MEDIUM, TaskStatus.TO_DO, null, now, now, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);

        Task ownedTask = taskRepository.save(new Task(
                UUID.randomUUID(), ownerA, catA.id(), "Valid owned", null, null, null,
                TaskPriority.HIGH, TaskStatus.TO_DO, null, now, now, 0));

        statusEventRepository.save(new TaskStatusEvent(
                UUID.randomUUID(), ownerA, ownedTask.id(), null, TaskStatus.TO_DO, now));
        assertThat(statusEventRepository.findByOwnerAndChangedAtBetween(
                ownerA, now.minusSeconds(10), now.plusSeconds(10))).hasSize(1);

        assertThat(categoryRepository.deleteByIdAndOwnerId(catA.id(), ownerA)).isTrue();
        Task afterDelete = taskRepository.findByIdAndOwnerId(ownedTask.id(), ownerA).orElseThrow();
        assertThat(afterDelete.categoryId()).isNull();
    }
}
