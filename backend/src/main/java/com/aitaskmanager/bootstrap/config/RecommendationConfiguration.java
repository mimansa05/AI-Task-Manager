package com.aitaskmanager.bootstrap.config;

import com.aitaskmanager.application.recommendation.AiConsentRepositoryPort;
import com.aitaskmanager.application.recommendation.AiRecommendationGateway;
import com.aitaskmanager.application.recommendation.RecommendationRepositoryPort;
import com.aitaskmanager.application.recommendation.RecommendationService;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RecommendationConfiguration {

    @Bean
    public RecommendationService recommendationService(
            AiConsentRepositoryPort consentRepository,
            RecommendationRepositoryPort recommendationRepository,
            TaskRepositoryPort taskRepository,
            AiRecommendationGateway aiGateway,
            Clock clock,
            @Value("${app.ai.disclosure-version:2026-12-15.v1}") String disclosureVersion) {
        return new RecommendationService(
                consentRepository,
                recommendationRepository,
                taskRepository,
                aiGateway,
                clock,
                disclosureVersion);
    }
}
