package com.aitaskmanager.application.recommendation;

import com.aitaskmanager.domain.recommendation.RecommendationItem;
import com.aitaskmanager.domain.recommendation.RecommendationRun;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecommendationRepositoryPort {

    RecommendationRun saveRun(RecommendationRun run);

    RecommendationItem saveItem(RecommendationItem item);

    Optional<RecommendationRun> findLatestByOwner(UUID ownerId);

    List<RecommendationItem> findItemsByRunIdAndOwnerId(UUID runId, UUID ownerId);

    Optional<RecommendationItem> findItemByIdAndOwnerId(UUID itemId, UUID ownerId);

    void deleteAllByOwnerId(UUID ownerId);
}
