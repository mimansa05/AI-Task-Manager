package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.auth.AuthToken;
import com.aitaskmanager.domain.auth.TokenPurpose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "auth_token")
public class AuthTokenEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 32)
    private TokenPurpose purpose;

    @Column(name = "token_hash", nullable = false, unique = true)
    private byte[] tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuthTokenEntity() {
    }

    public static AuthTokenEntity fromDomain(AuthToken token) {
        AuthTokenEntity entity = new AuthTokenEntity();
        entity.id = token.id();
        entity.userId = token.userId();
        entity.purpose = token.purpose();
        entity.tokenHash = token.tokenHash();
        entity.expiresAt = token.expiresAt();
        entity.consumedAt = token.consumedAt();
        entity.createdAt = token.createdAt();
        return entity;
    }

    public AuthToken toDomain() {
        return new AuthToken(id, userId, purpose, tokenHash, expiresAt, consumedAt, createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public TokenPurpose getPurpose() {
        return purpose;
    }

    public byte[] getTokenHash() {
        return tokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
