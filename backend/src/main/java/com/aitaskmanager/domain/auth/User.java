package com.aitaskmanager.domain.auth;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Individual account owner domain model.
 */
public record User(
        UUID id,
        String email,
        String emailNormalized,
        String passwordHash,
        Instant emailVerifiedAt,
        String timeZone,
        Instant createdAt,
        Instant updatedAt) {

    public boolean isVerified() {
        return emailVerifiedAt != null;
    }

    public static String normalizeEmail(String rawEmail) {
        return rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
    }
}
