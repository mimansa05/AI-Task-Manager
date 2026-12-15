package com.aitaskmanager.domain.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Rotating opaque refresh session persisted only by cryptographic token hash.
 */
public record RefreshSession(
        UUID id,
        UUID userId,
        byte[] tokenHash,
        Instant expiresAt,
        Instant rotatedAt,
        Instant revokedAt,
        Instant createdAt) {

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && rotatedAt == null && expiresAt.isAfter(now);
    }
}
