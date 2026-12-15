package com.aitaskmanager.domain.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Single-use, expiring, hashed verification or password-reset token.
 */
public record AuthToken(
        UUID id,
        UUID userId,
        TokenPurpose purpose,
        byte[] tokenHash,
        Instant expiresAt,
        Instant consumedAt,
        Instant createdAt) {

    public boolean isUsableAt(Instant now) {
        return consumedAt == null && expiresAt.isAfter(now);
    }
}
