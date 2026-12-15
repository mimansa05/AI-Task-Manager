package com.aitaskmanager.domain.recommendation;

import java.time.Instant;
import java.util.UUID;

/**
 * Ranked recommendation entry linked to an owner's task with user dismissal/selection tracking.
 */
public record RecommendationItem(
        UUID id,
        UUID runId,
        UUID ownerId,
        UUID taskId,
        int rank,
        String reason,
        Instant dismissedAt,
        Instant selectedAt) {
}
