package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.auth.EmailMessageType;
import com.aitaskmanager.domain.auth.EmailOutbox;
import com.aitaskmanager.domain.auth.OutboxState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_outbox")
public class EmailOutboxEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "task_id")
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 40)
    private EmailMessageType messageType;

    @Column(name = "dedupe_key", nullable = false, unique = true, length = 200)
    private String dedupeKey;

    @Column(name = "protected_payload")
    private byte[] protectedPayload;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 20)
    private OutboxState state;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error_code", length = 64)
    private String lastErrorCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EmailOutboxEntity() {
    }

    public static EmailOutboxEntity fromDomain(EmailOutbox outbox) {
        EmailOutboxEntity entity = new EmailOutboxEntity();
        entity.id = outbox.id();
        entity.ownerId = outbox.ownerId();
        entity.taskId = outbox.taskId();
        entity.messageType = outbox.messageType();
        entity.dedupeKey = outbox.dedupeKey();
        entity.protectedPayload = outbox.protectedPayload();
        entity.state = outbox.state();
        entity.attemptCount = outbox.attemptCount();
        entity.nextAttemptAt = outbox.nextAttemptAt();
        entity.sentAt = outbox.sentAt();
        entity.lastErrorCode = outbox.lastErrorCode();
        entity.createdAt = outbox.createdAt();
        return entity;
    }

    public EmailOutbox toDomain() {
        return new EmailOutbox(
                id,
                ownerId,
                taskId,
                messageType,
                dedupeKey,
                protectedPayload,
                state,
                attemptCount,
                nextAttemptAt,
                sentAt,
                lastErrorCode,
                createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getTaskId() {
        return taskId;
    }

    public EmailMessageType getMessageType() {
        return messageType;
    }

    public String getDedupeKey() {
        return dedupeKey;
    }

    public byte[] getProtectedPayload() {
        return protectedPayload;
    }

    public OutboxState getState() {
        return state;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public String getLastErrorCode() {
        return lastErrorCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
