package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task")
public class TaskEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "due_time_zone", length = 64)
    private String dueTimeZone;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 16)
    private TaskPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private TaskStatus status;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected TaskEntity() {
    }

    public static TaskEntity fromDomain(Task task) {
        TaskEntity entity = new TaskEntity();
        entity.id = task.id();
        entity.ownerId = task.ownerId();
        entity.categoryId = task.categoryId();
        entity.title = task.title();
        entity.details = task.details();
        entity.dueAt = task.dueAt();
        entity.dueTimeZone = task.dueTimeZone();
        entity.priority = task.priority();
        entity.status = task.status();
        entity.completedAt = task.completedAt();
        entity.createdAt = task.createdAt();
        entity.updatedAt = task.updatedAt();
        entity.version = task.version();
        return entity;
    }

    public void applyUpdate(Task task) {
        this.categoryId = task.categoryId();
        this.title = task.title();
        this.details = task.details();
        this.dueAt = task.dueAt();
        this.dueTimeZone = task.dueTimeZone();
        this.priority = task.priority();
        this.status = task.status();
        this.completedAt = task.completedAt();
        this.updatedAt = task.updatedAt();
    }

    public Task toDomain() {
        return new Task(
                id,
                ownerId,
                categoryId,
                title,
                details,
                dueAt,
                dueTimeZone,
                priority,
                status,
                completedAt,
                createdAt,
                updatedAt,
                version);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public String getTitle() {
        return title;
    }

    public String getDetails() {
        return details;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public String getDueTimeZone() {
        return dueTimeZone;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public int getVersion() {
        return version;
    }
}
