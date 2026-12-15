package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.AiConsentEntity;
import com.aitaskmanager.adapters.out.persistence.entity.RecommendationItemEntity;
import com.aitaskmanager.adapters.out.persistence.entity.RecommendationRunEntity;
import com.aitaskmanager.application.recommendation.AiConsentRepositoryPort;
import com.aitaskmanager.application.recommendation.RecommendationRepositoryPort;
import com.aitaskmanager.domain.recommendation.AiConsent;
import com.aitaskmanager.domain.recommendation.RecommendationItem;
import com.aitaskmanager.domain.recommendation.RecommendationRun;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner-scoped PostgreSQL persistence adapters for AI consent and recommendation runs/items.
 */
@Repository
public class RecommendationPersistenceAdapter implements AiConsentRepositoryPort, RecommendationRepositoryPort {

    private final SpringDataAiConsentRepository consentRepository;
    private final SpringDataRecommendationRunRepository runRepository;
    private final SpringDataRecommendationItemRepository itemRepository;

    public RecommendationPersistenceAdapter(
            SpringDataAiConsentRepository consentRepository,
            SpringDataRecommendationRunRepository runRepository,
            SpringDataRecommendationItemRepository itemRepository) {
        this.consentRepository = consentRepository;
        this.runRepository = runRepository;
        this.itemRepository = itemRepository;
    }

    @Override
    public Optional<AiConsent> findByOwnerId(UUID ownerId) {
        return consentRepository.findById(ownerId).map(AiConsentEntity::toDomain);
    }

    @Override
    @Transactional
    public AiConsent save(AiConsent consent) {
        return consentRepository.save(AiConsentEntity.fromDomain(consent)).toDomain();
    }

    @Override
    @Transactional
    public RecommendationRun saveRun(RecommendationRun run) {
        return runRepository.save(RecommendationRunEntity.fromDomain(run)).toDomain();
    }

    @Override
    @Transactional
    public RecommendationItem saveItem(RecommendationItem item) {
        return itemRepository.save(RecommendationItemEntity.fromDomain(item)).toDomain();
    }

    @Override
    public Optional<RecommendationRun> findLatestByOwner(UUID ownerId) {
        return runRepository.findTopByOwnerIdOrderByGeneratedAtDesc(ownerId)
                .map(RecommendationRunEntity::toDomain);
    }

    @Override
    public List<RecommendationItem> findItemsByRunIdAndOwnerId(UUID runId, UUID ownerId) {
        return itemRepository.findByRunIdAndOwnerIdOrderByRankAsc(runId, ownerId).stream()
                .map(RecommendationItemEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<RecommendationItem> findItemByIdAndOwnerId(UUID itemId, UUID ownerId) {
        return itemRepository.findByIdAndOwnerId(itemId, ownerId)
                .map(RecommendationItemEntity::toDomain);
    }

    @Override
    @Transactional
    public void deleteAllByOwnerId(UUID ownerId) {
        itemRepository.deleteAllByOwnerId(ownerId);
        runRepository.deleteAllByOwnerId(ownerId);
    }
}
