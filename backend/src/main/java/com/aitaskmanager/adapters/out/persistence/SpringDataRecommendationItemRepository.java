package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.RecommendationItemEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataRecommendationItemRepository extends JpaRepository<RecommendationItemEntity, UUID> {

    List<RecommendationItemEntity> findByRunIdAndOwnerIdOrderByRankAsc(UUID runId, UUID ownerId);

    Optional<RecommendationItemEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    void deleteAllByOwnerId(UUID ownerId);
}
