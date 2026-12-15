package com.aitaskmanager.integration.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import com.aitaskmanager.support.IntegrationTestBase;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

class TaskRepositoryTest extends IntegrationTestBase {

    @Autowired
    private TaskRepositoryPort taskRepository;

    @Autowired
    private UserRepositoryPort userRepository;

    @Test
    void enforcesOwnerIsolationAndOptimisticVersionConflict() {
        Instant now = Instant.now();
        UUID ownerA = UUID.randomUUID();
        UUID ownerB = UUID.randomUUID();
        userRepository.save(new User(ownerA, "a-" + ownerA + "@example.com", "a-" + ownerA + "@example.com",
                "hash", now, "UTC", now, now));
        userRepository.save(new User(ownerB, "b-" + ownerB + "@example.com", "b-" + ownerB + "@example.com",
                "hash", now, "UTC", now, now));

        Task saved = taskRepository.save(new Task(
                UUID.randomUUID(), ownerA, null, "Owned task", "Details",
                now.plusSeconds(3600), "UTC", TaskPriority.HIGH, TaskStatus.TO_DO,
                null, now, now, 0));

        assertThat(taskRepository.findByIdAndOwnerId(saved.id(), ownerA)).isPresent();
        assertThat(taskRepository.findByIdAndOwnerId(saved.id(), ownerB)).isEmpty();
        assertThat(taskRepository.deleteByIdAndOwnerId(saved.id(), ownerB)).isFalse();

        Task updated = taskRepository.save(new Task(
                saved.id(), ownerA, null, "Updated", "Details",
                saved.dueAt(), "UTC", TaskPriority.HIGH, TaskStatus.IN_PROGRESS,
                null, saved.createdAt(), Instant.now(), saved.version()));
        assertThat(updated.version()).isGreaterThan(saved.version());

        assertThatThrownBy(() -> taskRepository.save(new Task(
                saved.id(), ownerA, null, "Stale", "Details",
                saved.dueAt(), "UTC", TaskPriority.LOW, TaskStatus.TO_DO,
                null, saved.createdAt(), Instant.now(), saved.version())))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
