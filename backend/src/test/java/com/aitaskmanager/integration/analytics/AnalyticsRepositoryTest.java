package com.aitaskmanager.integration.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.application.analytics.AnalyticsService;
import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import com.aitaskmanager.support.IntegrationTestBase;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AnalyticsRepositoryTest extends IntegrationTestBase {

    @Autowired
    private UserRepositoryPort userRepository;

    @Autowired
    private TaskService taskService;

    @Autowired
    private AnalyticsService analyticsService;

    @Test
    void isolatesAnalyticsByOwnerAndExcludesDeletedTasks() {
        Instant now = Instant.now();
        UUID ownerA = UUID.randomUUID();
        UUID ownerB = UUID.randomUUID();
        userRepository.save(new User(ownerA, "ana-a-" + ownerA + "@example.com",
                "ana-a-" + ownerA + "@example.com", "hash", now, "UTC", now, now));
        userRepository.save(new User(ownerB, "ana-b-" + ownerB + "@example.com",
                "ana-b-" + ownerB + "@example.com", "hash", now, "UTC", now, now));

        Task taskA = taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "Task A", null, now.plusSeconds(3600), "UTC", TaskPriority.HIGH, TaskStatus.TO_DO, null));
        taskService.update(ownerA, taskA.id(), new TaskService.UpdateTaskCommand(
                taskA.version(), null, null, false, null, false, null, null, TaskStatus.DONE, null, false));

        Task deletedA = taskService.create(ownerA, new TaskService.CreateTaskCommand(
                "Deleted A", null, now.plusSeconds(3600), "UTC", TaskPriority.LOW, TaskStatus.TO_DO, null));
        taskService.delete(ownerA, deletedA.id());

        taskService.create(ownerB, new TaskService.CreateTaskCommand(
                "Task B", null, now.minusSeconds(3600), "UTC", TaskPriority.MEDIUM, TaskStatus.TO_DO, null));

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        AnalyticsService.AnalyticsSummary summaryA = analyticsService.summarize(ownerA, today, today, "UTC");
        assertThat(summaryA.tasksCreated()).isEqualTo(1);
        assertThat(summaryA.tasksCompleted()).isEqualTo(1);
        assertThat(summaryA.overdueTasks()).isZero();
    }
}
