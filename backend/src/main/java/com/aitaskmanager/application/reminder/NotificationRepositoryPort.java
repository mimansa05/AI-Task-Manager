package com.aitaskmanager.application.reminder;

import com.aitaskmanager.domain.reminder.ReminderKind;
import com.aitaskmanager.domain.reminder.UserNotification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepositoryPort {

    UserNotification save(UserNotification notification);

    boolean existsByReminderId(UUID reminderId);

    Optional<UserNotification> findByIdAndOwnerId(UUID notificationId, UUID ownerId);

    NotificationPage findByOwner(UUID ownerId, boolean unreadOnly, int page, int size);

    int markAllReadForOwner(UUID ownerId, Instant readAt);

    record NotificationView(
            UUID id,
            UUID taskId,
            String taskTitle,
            ReminderKind kind,
            Instant scheduledAt,
            Instant createdAt,
            Instant readAt) {
    }

    record NotificationPage(
            List<NotificationView> items,
            long unreadCount,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }
}
