package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.ReminderScheduleEntity;
import com.aitaskmanager.adapters.out.persistence.entity.UserNotificationEntity;
import com.aitaskmanager.application.reminder.NotificationRepositoryPort;
import com.aitaskmanager.application.reminder.ReminderScheduleRepositoryPort;
import com.aitaskmanager.domain.reminder.ReminderKind;
import com.aitaskmanager.domain.reminder.ReminderSchedule;
import com.aitaskmanager.domain.reminder.ReminderState;
import com.aitaskmanager.domain.reminder.UserNotification;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL persistence adapters for reminder schedules and user notifications.
 */
@Repository
public class ReminderPersistenceAdapter implements ReminderScheduleRepositoryPort, NotificationRepositoryPort {

    private final SpringDataReminderScheduleRepository reminderRepository;
    private final SpringDataUserNotificationRepository notificationRepository;
    private final SpringDataTaskRepository taskRepository;

    public ReminderPersistenceAdapter(
            SpringDataReminderScheduleRepository reminderRepository,
            SpringDataUserNotificationRepository notificationRepository,
            SpringDataTaskRepository taskRepository) {
        this.reminderRepository = reminderRepository;
        this.notificationRepository = notificationRepository;
        this.taskRepository = taskRepository;
    }

    @Override
    @Transactional
    public ReminderSchedule save(ReminderSchedule schedule) {
        return reminderRepository.save(ReminderScheduleEntity.fromDomain(schedule)).toDomain();
    }

    @Override
    public Optional<ReminderSchedule> findById(UUID id) {
        return reminderRepository.findById(id).map(ReminderScheduleEntity::toDomain);
    }

    @Override
    public int findMaxGenerationForTask(UUID taskId) {
        return reminderRepository.findMaxGenerationForTask(taskId);
    }

    @Override
    @Transactional
    public void cancelPendingForTask(UUID ownerId, UUID taskId) {
        reminderRepository.cancelPendingForTask(ownerId, taskId);
    }

    @Override
    @Transactional
    public List<ReminderSchedule> claimDueReminders(Instant now, Instant leaseUntil, int batchSize) {
        List<ReminderScheduleEntity> locked = reminderRepository.findAndLockDueReminders(now, batchSize);
        List<ReminderSchedule> claimed = new ArrayList<>(locked.size());
        for (ReminderScheduleEntity entity : locked) {
            ReminderSchedule r = entity.toDomain();
            ReminderSchedule updated = new ReminderSchedule(
                    r.id(),
                    r.ownerId(),
                    r.taskId(),
                    r.deadlineGeneration(),
                    r.kind(),
                    r.scheduledAt(),
                    ReminderState.CLAIMED,
                    leaseUntil,
                    r.attemptCount() + 1,
                    r.lastErrorCode(),
                    r.createdAt());
            claimed.add(reminderRepository.save(ReminderScheduleEntity.fromDomain(updated)).toDomain());
        }
        return claimed;
    }

    @Override
    @Transactional
    public UserNotification save(UserNotification notification) {
        return notificationRepository.save(UserNotificationEntity.fromDomain(notification)).toDomain();
    }

    @Override
    public boolean existsByReminderId(UUID reminderId) {
        return notificationRepository.existsByReminderId(reminderId);
    }

    @Override
    public Optional<UserNotification> findByIdAndOwnerId(UUID notificationId, UUID ownerId) {
        return notificationRepository.findByIdAndOwnerId(notificationId, ownerId)
                .map(UserNotificationEntity::toDomain);
    }

    @Override
    public NotificationPage findByOwner(UUID ownerId, boolean unreadOnly, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<UserNotificationEntity> rawPage = unreadOnly
                ? notificationRepository.findByOwnerIdAndReadAtIsNullOrderByCreatedAtDesc(ownerId, pageable)
                : notificationRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId, pageable);
        long unreadCount = notificationRepository.countByOwnerIdAndReadAtIsNull(ownerId);

        List<NotificationView> views = rawPage.getContent().stream().map(entity -> {
            UserNotification n = entity.toDomain();
            String taskTitle = taskRepository.findByIdAndOwnerId(n.taskId(), n.ownerId())
                    .map(t -> t.getTitle())
                    .orElse("Task");
            ReminderSchedule schedule = reminderRepository.findById(n.reminderId())
                    .map(ReminderScheduleEntity::toDomain)
                    .orElse(null);
            ReminderKind kind = schedule != null ? schedule.kind() : ReminderKind.AT_DEADLINE;
            Instant scheduledAt = schedule != null ? schedule.scheduledAt() : n.createdAt();
            return new NotificationView(n.id(), n.taskId(), taskTitle, kind, scheduledAt, n.createdAt(), n.readAt());
        }).toList();

        return new NotificationPage(
                views,
                unreadCount,
                rawPage.getNumber(),
                rawPage.getSize(),
                rawPage.getTotalElements(),
                rawPage.getTotalPages());
    }

    @Override
    @Transactional
    public int markAllReadForOwner(UUID ownerId, Instant readAt) {
        return notificationRepository.markAllRead(ownerId, readAt);
    }
}
