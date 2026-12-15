package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.auth.RefreshSession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_session")
public class RefreshSessionEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, unique = true)
    private byte[] tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "rotated_at")
    private Instant rotatedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RefreshSessionEntity() {
    }

    public static RefreshSessionEntity fromDomain(RefreshSession session) {
        RefreshSessionEntity entity = new RefreshSessionEntity();
        entity.id = session.id();
        entity.userId = session.userId();
        entity.tokenHash = session.tokenHash();
        entity.expiresAt = session.expiresAt();
        entity.rotatedAt = session.rotatedAt();
        entity.revokedAt = session.revokedAt();
        entity.createdAt = session.createdAt();
        return entity;
    }

    public RefreshSession toDomain() {
        return new RefreshSession(id, userId, tokenHash, expiresAt, rotatedAt, revokedAt, createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public byte[] getTokenHash() {
        return tokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRotatedAt() {
        return rotatedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
