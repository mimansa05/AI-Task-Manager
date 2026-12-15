package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.recommendation.RecommendationResultState;
import com.aitaskmanager.domain.recommendation.RecommendationRun;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recommendation_run")
public class RecommendationRunEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "consent_disclosure_version", nullable = false, length = 32)
    private String consentDisclosureVersion;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_state", nullable = false, length = 32)
    private RecommendationResultState resultState;

    protected RecommendationRunEntity() {
    }

    public static RecommendationRunEntity fromDomain(RecommendationRun run) {
        RecommendationRunEntity entity = new RecommendationRunEntity();
        entity.id = run.id();
        entity.ownerId = run.ownerId();
        entity.consentDisclosureVersion = run.consentDisclosureVersion();
        entity.generatedAt = run.generatedAt();
        entity.resultState = run.resultState();
        return entity;
    }

    public RecommendationRun toDomain() {
        return new RecommendationRun(id, ownerId, consentDisclosureVersion, generatedAt, resultState);
    }
}
