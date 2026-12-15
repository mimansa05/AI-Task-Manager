package com.aitaskmanager.integration.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.adapters.out.email.EmailOutboxDispatcher;
import com.aitaskmanager.adapters.out.email.OutboxEmailCapture;
import com.aitaskmanager.adapters.out.email.ReminderOutboxWorker;
import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.application.reminder.NotificationRepositoryPort;
import com.aitaskmanager.application.task.TaskService;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import com.aitaskmanager.support.IntegrationTestBase;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReminderWorkerTest extends IntegrationTestBase {

    @Autowired
    private UserRepositoryPort userRepository;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ReminderOutboxWorker reminderWorker;

    @Autowired
    private EmailOutboxDispatcher outboxDispatcher;

    @Autowired
    private NotificationRepositoryPort notificationRepository;

    @Autowired
    private OutboxEmailCapture emailCapture;

    @BeforeEach
    void setUp() {
        emailCapture.clear();
    }

    @Test
    void dispatchesDueReminderIdempotentlyAndSuppressesCompletedTasks() {
        Instant now = Instant.now();
        UUID ownerId = UUID.randomUUID();
        userRepository.save(new User(ownerId, "rem-" + ownerId + "@example.com",
                "rem-" + ownerId + "@example.com", "hash", now, "UTC", now, now));

        Task dueSoon = taskService.create(ownerId, new TaskService.CreateTaskCommand(
                "Urgent task", null, now.plusSeconds(1), "UTC",
                TaskPriority.HIGH, TaskStatus.TO_DO, null));

        Task completedBeforeDispatch = taskService.create(ownerId, new TaskService.CreateTaskCommand(
                "Completed task", null, now.plusSeconds(1), "UTC",
                TaskPriority.LOW, TaskStatus.TO_DO, null));
        taskService.update(ownerId, completedBeforeDispatch.id(), new TaskService.UpdateTaskCommand(
                completedBeforeDispatch.version(), null, null, false, null, false, null,
                null, TaskStatus.DONE, null, false));

        reminderWorker.processDueRemindersAt(now.plusSeconds(10));
        reminderWorker.processDueRemindersAt(now.plusSeconds(15));
        outboxDispatcher.dispatchPendingAt(now.plusSeconds(20));

        var page = notificationRepository.findByOwner(ownerId, false, 0, 20);
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().taskId()).isEqualTo(dueSoon.id());
        assertThat(emailCapture.all()).hasSize(1);
    }
}
