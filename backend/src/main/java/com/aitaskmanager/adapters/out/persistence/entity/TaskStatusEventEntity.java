package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.task.TaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task_status_event")
public class TaskStatusEventEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 16)
    private TaskStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16)
    private TaskStatus toStatus;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected TaskStatusEventEntity() {
    }

    public static TaskStatusEventEntity fromDomain(TaskStatusEvent event) {
        TaskStatusEventEntity entity = new TaskStatusEventEntity();
        entity.id = event.id();
        entity.ownerId = event.ownerId();
        entity.taskId = event.taskId();
        entity.fromStatus = event.fromStatus();
        entity.toStatus = event.toStatus();
        entity.changedAt = event.changedAt();
        return entity;
    }

    public TaskStatusEvent toDomain() {
        return new TaskStatusEvent(id, ownerId, taskId, fromStatus, toStatus, changedAt);
    }
}
