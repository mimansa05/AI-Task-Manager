package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.recommendation.RecommendationItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recommendation_item")
public class RecommendationItemEntity {

    @Id
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "rank", nullable = false)
    private int rank;

    @Column(name = "reason", nullable = false, length = 400)
    private String reason;

    @Column(name = "dismissed_at")
    private Instant dismissedAt;

    @Column(name = "selected_at")
    private Instant selectedAt;

    protected RecommendationItemEntity() {
    }

    public static RecommendationItemEntity fromDomain(RecommendationItem item) {
        RecommendationItemEntity entity = new RecommendationItemEntity();
        entity.id = item.id();
        entity.runId = item.runId();
        entity.ownerId = item.ownerId();
        entity.taskId = item.taskId();
        entity.rank = item.rank();
        entity.reason = item.reason();
        entity.dismissedAt = item.dismissedAt();
        entity.selectedAt = item.selectedAt();
        return entity;
    }

    public RecommendationItem toDomain() {
        return new RecommendationItem(id, runId, ownerId, taskId, rank, reason, dismissedAt, selectedAt);
    }
}
