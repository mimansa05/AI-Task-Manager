package com.aitaskmanager.application.recommendation;

import com.aitaskmanager.domain.recommendation.AiConsent;
import java.util.Optional;
import java.util.UUID;

public interface AiConsentRepositoryPort {

    Optional<AiConsent> findByOwnerId(UUID ownerId);

    AiConsent save(AiConsent consent);
}
