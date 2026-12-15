package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.recommendation.AiConsent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_consent")
public class AiConsentEntity {

    @Id
    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "disclosure_version", nullable = false, length = 32)
    private String disclosureVersion;

    @Column(name = "consented_at")
    private Instant consentedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AiConsentEntity() {
    }

    public static AiConsentEntity fromDomain(AiConsent consent) {
        AiConsentEntity entity = new AiConsentEntity();
        entity.ownerId = consent.ownerId();
        entity.disclosureVersion = consent.disclosureVersion();
        entity.consentedAt = consent.consentedAt();
        entity.revokedAt = consent.revokedAt();
        return entity;
    }

    public AiConsent toDomain() {
        return new AiConsent(ownerId, disclosureVersion, consentedAt, revokedAt);
    }
}
