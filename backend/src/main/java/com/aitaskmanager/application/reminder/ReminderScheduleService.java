package com.aitaskmanager.application.reminder;

import com.aitaskmanager.application.task.TaskLifecycleObserver;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.reminder.ReminderKind;
import com.aitaskmanager.domain.reminder.ReminderSchedule;
import com.aitaskmanager.domain.reminder.ReminderState;
import com.aitaskmanager.domain.reminder.UserNotification;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Schedules, cancels, and manages in-app notifications for fixed 24-hour and due-time reminders.
 */
public class ReminderScheduleService implements TaskLifecycleObserver {

    private static final Duration TWENTY_FOUR_HOURS = Duration.ofHours(24);

    private final ReminderScheduleRepositoryPort reminderRepository;
    private final NotificationRepositoryPort notificationRepository;
    private final Clock clock;

    public ReminderScheduleService(ReminderScheduleRepositoryPort reminderRepository, Clock clock) {
        this(reminderRepository, null, clock);
    }

    public ReminderScheduleService(
            ReminderScheduleRepositoryPort reminderRepository,
            NotificationRepositoryPort notificationRepository,
            Clock clock) {
        this.reminderRepository = reminderRepository;
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Override
    public void onTaskCreated(Task created) {
        scheduleForTask(created);
    }

    @Override
    public void onTaskUpdated(Task previous, Task updated) {
        if (updated.status() == TaskStatus.DONE || updated.dueAt() == null) {
            reminderRepository.cancelPendingForTask(updated.ownerId(), updated.id());
            return;
        }
        boolean deadlineChanged = !Objects.equals(previous.dueAt(), updated.dueAt());
        boolean reopenedWithDeadline = previous.status() == TaskStatus.DONE && updated.status() != TaskStatus.DONE;
        if (deadlineChanged || reopenedWithDeadline) {
            reminderRepository.cancelPendingForTask(updated.ownerId(), updated.id());
            scheduleForTask(updated);
        }
    }

    @Override
    public void onTaskStatusChanged(UUID ownerId, UUID taskId, TaskStatus fromStatus, TaskStatus toStatus) {
        if (toStatus == TaskStatus.DONE) {
            reminderRepository.cancelPendingForTask(ownerId, taskId);
        }
    }

    @Override
    public void onTaskDeleted(UUID ownerId, UUID taskId) {
        reminderRepository.cancelPendingForTask(ownerId, taskId);
    }

    public NotificationRepositoryPort.NotificationPage listNotifications(
            UUID ownerId,
            boolean unreadOnly,
            int page,
            int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        return notificationRepository.findByOwner(ownerId, unreadOnly, safePage, safeSize);
    }

    public NotificationRepositoryPort.NotificationView markRead(UUID ownerId, UUID notificationId) {
        UserNotification existing = notificationRepository.findByIdAndOwnerId(notificationId, ownerId)
                .orElseThrow(() -> DomainException.notFound("NOTIFICATION_NOT_FOUND", "Notification not found."));
        if (existing.readAt() == null) {
            notificationRepository.save(new UserNotification(
                    existing.id(),
                    existing.ownerId(),
                    existing.taskId(),
                    existing.reminderId(),
                    existing.createdAt(),
                    clock.instant()));
        }
        return notificationRepository.findByOwner(ownerId, false, 0, 100).items().stream()
                .filter(v -> v.id().equals(notificationId))
                .findFirst()
                .orElseThrow(() -> DomainException.notFound("NOTIFICATION_NOT_FOUND", "Notification not found."));
    }

    public int markAllRead(UUID ownerId) {
        return notificationRepository.markAllReadForOwner(ownerId, clock.instant());
    }

    private void scheduleForTask(Task task) {
        if (task.status() == TaskStatus.DONE || task.dueAt() == null) {
            return;
        }
        Instant now = clock.instant();
        Instant dueAt = task.dueAt();
        if (!dueAt.isAfter(now)) {
            return;
        }

        int nextGen = reminderRepository.findMaxGenerationForTask(task.id()) + 1;
        Instant before24h = dueAt.minus(TWENTY_FOUR_HOURS);
        if (before24h.isAfter(now)) {
            reminderRepository.save(new ReminderSchedule(
                    UUID.randomUUID(),
                    task.ownerId(),
                    task.id(),
                    nextGen,
                    ReminderKind.BEFORE_24_HOURS,
                    before24h,
                    ReminderState.PENDING,
                    null,
                    0,
                    null,
                    now));
        }

        reminderRepository.save(new ReminderSchedule(
                UUID.randomUUID(),
                task.ownerId(),
                task.id(),
                nextGen,
                ReminderKind.AT_DEADLINE,
                dueAt,
                ReminderState.PENDING,
                null,
                0,
                null,
                now));
    }
}
