package com.aitaskmanager.adapters.in.rest.recommendation;

import com.aitaskmanager.application.recommendation.RecommendationService;
import com.aitaskmanager.application.recommendation.RecommendationService.ConsentStatusView;
import com.aitaskmanager.application.recommendation.RecommendationService.EnrichedItem;
import com.aitaskmanager.application.recommendation.RecommendationService.RecommendationView;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.domain.recommendation.RecommendationItem;
import com.aitaskmanager.domain.recommendation.RecommendationResultState;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-scoped REST controller for AI data-sharing consent and ranked task recommendations.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final CurrentUserProvider currentUserProvider;

    public RecommendationController(
            RecommendationService recommendationService,
            CurrentUserProvider currentUserProvider) {
        this.recommendationService = recommendationService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/consent")
    public ResponseEntity<AiConsentResponse> getConsent() {
        UUID ownerId = currentUserProvider.requireUserId();
        return ResponseEntity.ok(toConsentResponse(recommendationService.getConsentStatus(ownerId)));
    }

    @PostMapping("/consent")
    @Transactional
    public ResponseEntity<AiConsentResponse> grantConsent(@Valid @RequestBody GrantAiConsentRequest request) {
        UUID ownerId = currentUserProvider.requireUserId();
        ConsentStatusView status = recommendationService.grantConsent(ownerId, request.disclosureVersion());
        return ResponseEntity.ok(toConsentResponse(status));
    }

    @DeleteMapping("/consent")
    @Transactional
    public ResponseEntity<Void> revokeConsent() {
        UUID ownerId = currentUserProvider.requireUserId();
        recommendationService.revokeConsent(ownerId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/recommendations")
    public ResponseEntity<RecommendationRunResponse> getRecommendations() {
        UUID ownerId = currentUserProvider.requireUserId();
        return ResponseEntity.ok(toRunResponse(recommendationService.getLatestRecommendations(ownerId)));
    }

    @PostMapping("/recommendations/generate")
    @Transactional
    public ResponseEntity<RecommendationRunResponse> generateRecommendations() {
        UUID ownerId = currentUserProvider.requireUserId();
        return ResponseEntity.ok(toRunResponse(recommendationService.generateRecommendations(ownerId)));
    }

    @PostMapping("/recommendations/items/{itemId}/dismiss")
    @Transactional
    public ResponseEntity<RecommendationItemResponse> dismissItem(@PathVariable UUID itemId) {
        UUID ownerId = currentUserProvider.requireUserId();
        RecommendationItem item = recommendationService.dismissItem(ownerId, itemId);
        return ResponseEntity.ok(toItemOnlyResponse(item));
    }

    @PostMapping("/recommendations/items/{itemId}/select")
    @Transactional
    public ResponseEntity<RecommendationItemResponse> selectItem(@PathVariable UUID itemId) {
        UUID ownerId = currentUserProvider.requireUserId();
        RecommendationItem item = recommendationService.selectItem(ownerId, itemId);
        return ResponseEntity.ok(toItemOnlyResponse(item));
    }

    private AiConsentResponse toConsentResponse(ConsentStatusView view) {
        return new AiConsentResponse(
                view.consented(),
                view.disclosureVersion(),
                view.disclosureSummary(),
                view.disclosedFields(),
                view.consentedAt(),
                view.revokedAt());
    }

    private RecommendationRunResponse toRunResponse(RecommendationView view) {
        List<RecommendationItemResponse> items = view.items().stream()
                .map(this::toEnrichedResponse)
                .toList();
        return new RecommendationRunResponse(
                view.runId(),
                view.consentDisclosureVersion(),
                view.generatedAt(),
                view.resultState(),
                view.message(),
                items);
    }

    private RecommendationItemResponse toEnrichedResponse(EnrichedItem enriched) {
        RecommendationItem item = enriched.item();
        Task task = enriched.task();
        return new RecommendationItemResponse(
                item.id(),
                item.taskId(),
                task.title(),
                task.priority(),
                task.status(),
                task.dueAt(),
                item.rank(),
                item.reason(),
                item.dismissedAt(),
                item.selectedAt());
    }

    private RecommendationItemResponse toItemOnlyResponse(RecommendationItem item) {
        return new RecommendationItemResponse(
                item.id(),
                item.taskId(),
                "",
                null,
                null,
                null,
                item.rank(),
                item.reason(),
                item.dismissedAt(),
                item.selectedAt());
    }

    public record GrantAiConsentRequest(@NotBlank @Size(max = 32) String disclosureVersion) {
    }

    public record AiConsentResponse(
            boolean consented,
            String disclosureVersion,
            String disclosureSummary,
            List<String> disclosedFields,
            Instant consentedAt,
            Instant revokedAt) {
    }

    public record RecommendationItemResponse(
            UUID id,
            UUID taskId,
            String taskTitle,
            TaskPriority taskPriority,
            TaskStatus taskStatus,
            Instant taskDueAt,
            int rank,
            String reason,
            Instant dismissedAt,
            Instant selectedAt) {
    }

    public record RecommendationRunResponse(
            UUID runId,
            String consentDisclosureVersion,
            Instant generatedAt,
            RecommendationResultState resultState,
            String message,
            List<RecommendationItemResponse> items) {
    }
}
