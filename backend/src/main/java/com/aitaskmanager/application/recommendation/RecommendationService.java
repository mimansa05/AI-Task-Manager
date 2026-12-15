package com.aitaskmanager.application.recommendation;

import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.recommendation.AiConsent;
import com.aitaskmanager.domain.recommendation.RecommendationItem;
import com.aitaskmanager.domain.recommendation.RecommendationResultState;
import com.aitaskmanager.domain.recommendation.RecommendationRun;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Consent-gated AI recommendation use cases ensuring strict owner scoping and no implicit task mutations.
 */
public class RecommendationService {

    public static final List<String> DISCLOSED_FIELDS = List.of(
            "title", "details", "priority", "status", "dueAt");
    public static final String DISCLOSURE_SUMMARY =
            "When enabled, only your incomplete task titles, details, priority, status, and deadlines "
                    + "are sent to the configured AI provider. No email address or account identifier is shared.";

    private final AiConsentRepositoryPort consentRepository;
    private final RecommendationRepositoryPort recommendationRepository;
    private final TaskRepositoryPort taskRepository;
    private final AiRecommendationGateway aiGateway;
    private final Clock clock;
    private final String currentDisclosureVersion;

    public RecommendationService(
            AiConsentRepositoryPort consentRepository,
            RecommendationRepositoryPort recommendationRepository,
            TaskRepositoryPort taskRepository,
            AiRecommendationGateway aiGateway,
            Clock clock,
            String currentDisclosureVersion) {
        this.consentRepository = consentRepository;
        this.recommendationRepository = recommendationRepository;
        this.taskRepository = taskRepository;
        this.aiGateway = aiGateway;
        this.clock = clock;
        this.currentDisclosureVersion = currentDisclosureVersion;
    }

    public ConsentStatusView getConsentStatus(UUID ownerId) {
        Optional<AiConsent> consent = consentRepository.findByOwnerId(ownerId);
        boolean active = consent.map(c -> c.isActive(currentDisclosureVersion)).orElse(false);
        return new ConsentStatusView(
                active,
                currentDisclosureVersion,
                DISCLOSURE_SUMMARY,
                DISCLOSED_FIELDS,
                consent.map(AiConsent::consentedAt).orElse(null),
                consent.map(AiConsent::revokedAt).orElse(null));
    }

    public ConsentStatusView grantConsent(UUID ownerId, String disclosureVersion) {
        if (!currentDisclosureVersion.equals(disclosureVersion)) {
            throw DomainException.validation(
                    "DISCLOSURE_VERSION_MISMATCH",
                    "Review and accept the current data-sharing disclosure version.");
        }
        Instant now = clock.instant();
        AiConsent saved = consentRepository.save(new AiConsent(
                ownerId, currentDisclosureVersion, now, null));
        return new ConsentStatusView(
                true,
                currentDisclosureVersion,
                DISCLOSURE_SUMMARY,
                DISCLOSED_FIELDS,
                saved.consentedAt(),
                null);
    }

    public void revokeConsent(UUID ownerId) {
        Instant now = clock.instant();
        AiConsent existing = consentRepository.findByOwnerId(ownerId)
                .orElse(new AiConsent(ownerId, currentDisclosureVersion, null, now));
        consentRepository.save(new AiConsent(
                ownerId,
                existing.disclosureVersion(),
                existing.consentedAt(),
                now));
        recommendationRepository.deleteAllByOwnerId(ownerId);
    }

    public RecommendationView getLatestRecommendations(UUID ownerId) {
        requireActiveConsent(ownerId);
        Optional<RecommendationRun> latestOpt = recommendationRepository.findLatestByOwner(ownerId);
        if (latestOpt.isEmpty()) {
            return new RecommendationView(
                    null, currentDisclosureVersion, null,
                    RecommendationResultState.NOT_GENERATED,
                    "Generate recommendations to rank your incomplete tasks.",
                    List.of());
        }
        RecommendationRun run = latestOpt.get();
        List<RecommendationItem> items = recommendationRepository.findItemsByRunIdAndOwnerId(run.id(), ownerId);
        Map<UUID, Task> tasksById = loadOwnerTasksMap(ownerId);
        List<EnrichedItem> enriched = items.stream()
                .filter(item -> item.dismissedAt() == null && tasksById.containsKey(item.taskId()))
                .filter(item -> tasksById.get(item.taskId()).status() != TaskStatus.DONE)
                .map(item -> new EnrichedItem(item, tasksById.get(item.taskId())))
                .toList();
        String msg = run.resultState() == RecommendationResultState.EMPTY_ELIGIBLE_TASKS
                ? "No incomplete tasks available to recommend."
                : null;
        return new RecommendationView(
                run.id(), run.consentDisclosureVersion(), run.generatedAt(), run.resultState(), msg, enriched);
    }

    public RecommendationView generateRecommendations(UUID ownerId) {
        AiConsent consent = requireActiveConsent(ownerId);
        Instant now = clock.instant();
        List<Task> eligible = taskRepository.findAllByOwner(
                        ownerId,
                        new TaskRepositoryPort.TaskFilter(null, null, null, null, null, now, null),
                        0,
                        100)
                .items()
                .stream()
                .filter(task -> task.status() != TaskStatus.DONE)
                .toList();

        if (eligible.isEmpty()) {
            RecommendationRun emptyRun = recommendationRepository.saveRun(new RecommendationRun(
                    UUID.randomUUID(), ownerId, consent.disclosureVersion(), now,
                    RecommendationResultState.EMPTY_ELIGIBLE_TASKS));
            return new RecommendationView(
                    emptyRun.id(),
                    emptyRun.consentDisclosureVersion(),
                    emptyRun.generatedAt(),
                    RecommendationResultState.EMPTY_ELIGIBLE_TASKS,
                    "No incomplete tasks available to recommend.",
                    List.of());
        }

        List<AiRecommendationGateway.TaskCandidate> candidates = eligible.stream()
                .map(t -> new AiRecommendationGateway.TaskCandidate(
                        t.id(), t.title(), t.details(), t.priority(), t.status(),
                        t.dueAt(), t.isOverdueAt(now)))
                .toList();

        List<AiRecommendationGateway.SuggestedTask> rawSuggestions = aiGateway.recommend(candidates);
        Map<UUID, Task> eligibleById = eligible.stream()
                .collect(Collectors.toMap(Task::id, Function.identity()));

        RecommendationRun run = recommendationRepository.saveRun(new RecommendationRun(
                UUID.randomUUID(), ownerId, consent.disclosureVersion(), now, RecommendationResultState.READY));

        Set<UUID> seenTaskIds = new LinkedHashSet<>();
        List<EnrichedItem> stored = new ArrayList<>();
        int rank = 1;
        for (AiRecommendationGateway.SuggestedTask suggestion : rawSuggestions) {
            if (suggestion.taskId() == null || !eligibleById.containsKey(suggestion.taskId())) {
                continue;
            }
            if (!seenTaskIds.add(suggestion.taskId())) {
                continue;
            }
            String reason = sanitizeReason(suggestion.reason());
            RecommendationItem item = recommendationRepository.saveItem(new RecommendationItem(
                    UUID.randomUUID(),
                    run.id(),
                    ownerId,
                    suggestion.taskId(),
                    rank++,
                    reason,
                    null,
                    null));
            stored.add(new EnrichedItem(item, eligibleById.get(suggestion.taskId())));
            if (stored.size() >= 10) {
                break;
            }
        }

        return new RecommendationView(
                run.id(), run.consentDisclosureVersion(), run.generatedAt(),
                RecommendationResultState.READY, null, stored);
    }

    public RecommendationItem dismissItem(UUID ownerId, UUID itemId) {
        RecommendationItem item = recommendationRepository.findItemByIdAndOwnerId(itemId, ownerId)
                .orElseThrow(() -> DomainException.notFound("RECOMMENDATION_NOT_FOUND", "Recommendation not found."));
        return recommendationRepository.saveItem(new RecommendationItem(
                item.id(), item.runId(), item.ownerId(), item.taskId(), item.rank(), item.reason(),
                clock.instant(), item.selectedAt()));
    }

    public RecommendationItem selectItem(UUID ownerId, UUID itemId) {
        RecommendationItem item = recommendationRepository.findItemByIdAndOwnerId(itemId, ownerId)
                .orElseThrow(() -> DomainException.notFound("RECOMMENDATION_NOT_FOUND", "Recommendation not found."));
        return recommendationRepository.saveItem(new RecommendationItem(
                item.id(), item.runId(), item.ownerId(), item.taskId(), item.rank(), item.reason(),
                item.dismissedAt(), clock.instant()));
    }

    private AiConsent requireActiveConsent(UUID ownerId) {
        return consentRepository.findByOwnerId(ownerId)
                .filter(c -> c.isActive(currentDisclosureVersion))
                .orElseThrow(() -> DomainException.forbidden(
                        "AI_CONSENT_REQUIRED",
                        "AI recommendations require explicit consent to the current data-sharing disclosure."));
    }

    private Map<UUID, Task> loadOwnerTasksMap(UUID ownerId) {
        return taskRepository.findAllByOwner(ownerId, null, 0, 500).items().stream()
                .collect(Collectors.toMap(Task::id, Function.identity()));
    }

    private String sanitizeReason(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            return "Prioritized based on your task deadline and priority.";
        }
        return trimmed.length() > 400 ? trimmed.substring(0, 400) : trimmed;
    }

    public record ConsentStatusView(
            boolean consented,
            String disclosureVersion,
            String disclosureSummary,
            List<String> disclosedFields,
            Instant consentedAt,
            Instant revokedAt) {
    }

    public record EnrichedItem(RecommendationItem item, Task task) {
    }

    public record RecommendationView(
            UUID runId,
            String consentDisclosureVersion,
            Instant generatedAt,
            RecommendationResultState resultState,
            String message,
            List<EnrichedItem> items) {
    }
}
