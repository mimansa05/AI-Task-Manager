package com.aitaskmanager.application.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.common.ErrorCategory;
import com.aitaskmanager.domain.recommendation.AiConsent;
import com.aitaskmanager.domain.recommendation.RecommendationItem;
import com.aitaskmanager.domain.recommendation.RecommendationRun;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecommendationUseCaseTest {

    private Clock clock;
    private InMemoryConsentRepo consentRepo;
    private InMemoryRecommendationRepo recRepo;
    private InMemoryTaskRepo taskRepo;
    private AtomicInteger gatewayCalls;
    private RecommendationService service;
    private UUID ownerA;
    private UUID ownerB;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZoneOffset.UTC);
        consentRepo = new InMemoryConsentRepo();
        recRepo = new InMemoryRecommendationRepo();
        taskRepo = new InMemoryTaskRepo();
        gatewayCalls = new AtomicInteger();

        AiRecommendationGateway fakeGateway = candidates -> {
            gatewayCalls.incrementAndGet();
            List<AiRecommendationGateway.SuggestedTask> ranked = new ArrayList<>();
            int rank = 1;
            for (AiRecommendationGateway.TaskCandidate c : candidates) {
                ranked.add(new AiRecommendationGateway.SuggestedTask(c.taskId(), rank++, "High priority deadline"));
            }
            // Inject a spoofed cross-user task ID that must be filtered out by validation
            ranked.add(new AiRecommendationGateway.SuggestedTask(UUID.randomUUID(), 99, "Injected unknown task"));
            return ranked;
        };

        service = new RecommendationService(
                consentRepo, recRepo, taskRepo, fakeGateway, clock, "2026-12-15.v1");
        ownerA = UUID.randomUUID();
        ownerB = UUID.randomUUID();
    }

    @Test
    void blocksProviderCallWithoutConsentAndAfterRevocation() {
        taskRepo.save(sampleTask(ownerA, "A1", TaskStatus.TO_DO));

        assertThatThrownBy(() -> service.generateRecommendations(ownerA))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.FORBIDDEN);
        assertThat(gatewayCalls.get()).isZero();

        service.grantConsent(ownerA, "2026-12-15.v1");
        RecommendationService.RecommendationView view = service.generateRecommendations(ownerA);
        assertThat(gatewayCalls.get()).isEqualTo(1);
        assertThat(view.items()).hasSize(1);

        service.revokeConsent(ownerA);
        assertThatThrownBy(() -> service.generateRecommendations(ownerA))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.FORBIDDEN);
        assertThat(gatewayCalls.get()).isEqualTo(1);
    }

    @Test
    void filtersOutCompletedAndOtherUserTasksAndRejectsUnknownIdsFromModel() {
        Task openA = taskRepo.save(sampleTask(ownerA, "Open A", TaskStatus.TO_DO));
        taskRepo.save(sampleTask(ownerA, "Done A", TaskStatus.DONE));
        taskRepo.save(sampleTask(ownerB, "Secret B", TaskStatus.TO_DO));

        service.grantConsent(ownerA, "2026-12-15.v1");
        RecommendationService.RecommendationView view = service.generateRecommendations(ownerA);

        assertThat(view.items()).hasSize(1);
        assertThat(view.items().getFirst().item().taskId()).isEqualTo(openA.id());

        RecommendationItem dismissed = service.dismissItem(ownerA, view.items().getFirst().item().id());
        assertThat(dismissed.dismissedAt()).isNotNull();
    }

    private Task sampleTask(UUID owner, String title, TaskStatus status) {
        Instant now = clock.instant();
        return new Task(UUID.randomUUID(), owner, null, title, "details", now.plusSeconds(3600), "UTC",
                TaskPriority.HIGH, status, status == TaskStatus.DONE ? now : null, now, now, 0);
    }

    static final class InMemoryConsentRepo implements AiConsentRepositoryPort {
        final Map<UUID, AiConsent> store = new HashMap<>();

        @Override
        public Optional<AiConsent> findByOwnerId(UUID ownerId) {
            return Optional.ofNullable(store.get(ownerId));
        }

        @Override
        public AiConsent save(AiConsent consent) {
            store.put(consent.ownerId(), consent);
            return consent;
        }
    }

    static final class InMemoryRecommendationRepo implements RecommendationRepositoryPort {
        final List<RecommendationRun> runs = new ArrayList<>();
        final List<RecommendationItem> items = new ArrayList<>();

        @Override
        public RecommendationRun saveRun(RecommendationRun run) {
            runs.removeIf(r -> r.id().equals(run.id()));
            runs.add(run);
            return run;
        }

        @Override
        public RecommendationItem saveItem(RecommendationItem item) {
            items.removeIf(i -> i.id().equals(item.id()));
            items.add(item);
            return item;
        }

        @Override
        public Optional<RecommendationRun> findLatestByOwner(UUID ownerId) {
            return runs.stream().filter(r -> r.ownerId().equals(ownerId)).reduce((a, b) -> b);
        }

        @Override
        public List<RecommendationItem> findItemsByRunIdAndOwnerId(UUID runId, UUID ownerId) {
            return items.stream()
                    .filter(i -> i.runId().equals(runId) && i.ownerId().equals(ownerId))
                    .toList();
        }

        @Override
        public Optional<RecommendationItem> findItemByIdAndOwnerId(UUID itemId, UUID ownerId) {
            return items.stream()
                    .filter(i -> i.id().equals(itemId) && i.ownerId().equals(ownerId))
                    .findFirst();
        }

        @Override
        public void deleteAllByOwnerId(UUID ownerId) {
            runs.removeIf(r -> r.ownerId().equals(ownerId));
            items.removeIf(i -> i.ownerId().equals(ownerId));
        }
    }

    static final class InMemoryTaskRepo implements TaskRepositoryPort {
        final Map<UUID, Task> store = new HashMap<>();

        @Override
        public Task save(Task task) {
            store.put(task.id(), task);
            return task;
        }

        @Override
        public Optional<Task> findByIdAndOwnerId(UUID taskId, UUID ownerId) {
            return Optional.ofNullable(store.get(taskId)).filter(t -> t.ownerId().equals(ownerId));
        }

        @Override
        public TaskPage findAllByOwner(UUID ownerId, TaskFilter filter, int page, int size) {
            List<Task> filtered = store.values().stream()
                    .filter(t -> t.ownerId().equals(ownerId))
                    .filter(t -> filter == null || filter.status() == null || t.status() == filter.status())
                    .toList();
            return new TaskPage(filtered, page, size, filtered.size(), 1);
        }

        @Override
        public boolean deleteByIdAndOwnerId(UUID taskId, UUID ownerId) {
            return store.remove(taskId) != null;
        }
    }
}
