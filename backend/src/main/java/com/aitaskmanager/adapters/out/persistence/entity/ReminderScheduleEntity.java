package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.reminder.ReminderKind;
import com.aitaskmanager.domain.reminder.ReminderSchedule;
import com.aitaskmanager.domain.reminder.ReminderState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reminder_schedule")
public class ReminderScheduleEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "deadline_generation", nullable = false)
    private int deadlineGeneration;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 32)
    private ReminderKind kind;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 20)
    private ReminderState state;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "last_error_code", length = 64)
    private String lastErrorCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReminderScheduleEntity() {
    }

    public static ReminderScheduleEntity fromDomain(ReminderSchedule schedule) {
        ReminderScheduleEntity entity = new ReminderScheduleEntity();
        entity.id = schedule.id();
        entity.ownerId = schedule.ownerId();
        entity.taskId = schedule.taskId();
        entity.deadlineGeneration = schedule.deadlineGeneration();
        entity.kind = schedule.kind();
        entity.scheduledAt = schedule.scheduledAt();
        entity.state = schedule.state();
        entity.leaseUntil = schedule.leaseUntil();
        entity.attemptCount = schedule.attemptCount();
        entity.lastErrorCode = schedule.lastErrorCode();
        entity.createdAt = schedule.createdAt();
        return entity;
    }

    public ReminderSchedule toDomain() {
        return new ReminderSchedule(
                id,
                ownerId,
                taskId,
                deadlineGeneration,
                kind,
                scheduledAt,
                state,
                leaseUntil,
                attemptCount,
                lastErrorCode,
                createdAt);
    }
}
