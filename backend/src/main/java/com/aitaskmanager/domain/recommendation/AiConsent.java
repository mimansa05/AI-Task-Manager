package com.aitaskmanager.domain.recommendation;

import java.time.Instant;
import java.util.UUID;

/**
 * Per-owner explicit consent record tied to a specific AI data-sharing disclosure version.
 */
public record AiConsent(
        UUID ownerId,
        String disclosureVersion,
        Instant consentedAt,
        Instant revokedAt) {

    public boolean isActive(String requiredDisclosureVersion) {
        return consentedAt != null
                && revokedAt == null
                && requiredDisclosureVersion.equals(disclosureVersion);
    }
}
