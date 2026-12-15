package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.reminder.UserNotification;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_notification")
public class UserNotificationEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "reminder_id", nullable = false, unique = true)
    private UUID reminderId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected UserNotificationEntity() {
    }

    public static UserNotificationEntity fromDomain(UserNotification notification) {
        UserNotificationEntity entity = new UserNotificationEntity();
        entity.id = notification.id();
        entity.ownerId = notification.ownerId();
        entity.taskId = notification.taskId();
        entity.reminderId = notification.reminderId();
        entity.createdAt = notification.createdAt();
        entity.readAt = notification.readAt();
        return entity;
    }

    public UserNotification toDomain() {
        return new UserNotification(id, ownerId, taskId, reminderId, createdAt, readAt);
    }
}
