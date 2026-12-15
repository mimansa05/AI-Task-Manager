package com.aitaskmanager.domain.board;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Owner-scoped task category label with case-folded uniqueness key.
 */
public record Category(
        UUID id,
        UUID ownerId,
        String name,
        String normalizedName,
        Instant createdAt,
        Instant updatedAt) {

    public static String normalizeName(String rawName) {
        return rawName == null ? "" : rawName.trim().toLowerCase(Locale.ROOT);
    }
}
