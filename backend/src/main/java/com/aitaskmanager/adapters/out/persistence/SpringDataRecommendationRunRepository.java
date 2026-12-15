package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.RecommendationRunEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataRecommendationRunRepository extends JpaRepository<RecommendationRunEntity, UUID> {

    Optional<RecommendationRunEntity> findTopByOwnerIdOrderByGeneratedAtDesc(UUID ownerId);

    void deleteAllByOwnerId(UUID ownerId);
}
