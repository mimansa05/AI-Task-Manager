package com.aitaskmanager.domain.recommendation;

import java.time.Instant;
import java.util.UUID;

/**
 * Metadata for a single recommendation generation execution without storing raw prompts or payloads.
 */
public record RecommendationRun(
        UUID id,
        UUID ownerId,
        String consentDisclosureVersion,
        Instant generatedAt,
        RecommendationResultState resultState) {
}
