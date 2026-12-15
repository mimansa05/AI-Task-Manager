package com.aitaskmanager.application.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.common.ErrorCategory;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AnalyticsServiceTest {

    @Test
    void calculatesMetricsFromEventDatesDueDatesEndOfRangeStatusAndOverdueRules() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T18:00:00Z"), ZoneOffset.UTC);
        UUID ownerId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 15);

        UUID dueAndDoneId = UUID.randomUUID();
        UUID dueAndReopenedId = UUID.randomUUID();
        UUID createdOutsideDueInsideOverdueId = UUID.randomUUID();

        List<Task> tasks = List.of(
                new Task(dueAndDoneId, ownerId, null, "T1", null,
                        Instant.parse("2026-12-10T12:00:00Z"), "UTC",
                        TaskPriority.HIGH, TaskStatus.DONE, Instant.parse("2026-12-09T10:00:00Z"),
                        Instant.parse("2026-12-02T10:00:00Z"), Instant.parse("2026-12-09T10:00:00Z"), 1),
                new Task(dueAndReopenedId, ownerId, null, "T2", null,
                        Instant.parse("2026-12-12T12:00:00Z"), "UTC",
                        TaskPriority.MEDIUM, TaskStatus.TO_DO, null,
                        Instant.parse("2026-12-03T10:00:00Z"), Instant.parse("2026-12-13T10:00:00Z"), 2),
                new Task(createdOutsideDueInsideOverdueId, ownerId, null, "T3", null,
                        Instant.parse("2026-12-14T12:00:00Z"), "UTC",
                        TaskPriority.LOW, TaskStatus.IN_PROGRESS, null,
                        Instant.parse("2026-11-20T10:00:00Z"), Instant.parse("2026-11-20T10:00:00Z"), 0));

        List<TaskStatusEvent> events = List.of(
                new TaskStatusEvent(UUID.randomUUID(), ownerId, dueAndDoneId, null, TaskStatus.TO_DO,
                        Instant.parse("2026-12-02T10:00:00Z")),
                new TaskStatusEvent(UUID.randomUUID(), ownerId, dueAndDoneId, TaskStatus.TO_DO, TaskStatus.DONE,
                        Instant.parse("2026-12-09T10:00:00Z")),
                new TaskStatusEvent(UUID.randomUUID(), ownerId, dueAndReopenedId, null, TaskStatus.TO_DO,
                        Instant.parse("2026-12-03T10:00:00Z")),
                new TaskStatusEvent(UUID.randomUUID(), ownerId, dueAndReopenedId, TaskStatus.TO_DO, TaskStatus.DONE,
                        Instant.parse("2026-12-11T10:00:00Z")),
                new TaskStatusEvent(UUID.randomUUID(), ownerId, dueAndReopenedId, TaskStatus.DONE, TaskStatus.TO_DO,
                        Instant.parse("2026-12-13T10:00:00Z")));

        AnalyticsQueryPort queryPort = new AnalyticsQueryPort() {
            @Override
            public List<Task> findTasksForOwner(UUID owner) {
                return owner.equals(ownerId) ? tasks : List.of();
            }

            @Override
            public List<TaskStatusEvent> findStatusEventsForOwnerUpTo(UUID owner, Instant endInclusive) {
                return owner.equals(ownerId)
                        ? events.stream().filter(e -> !e.changedAt().isAfter(endInclusive)).toList()
                        : List.of();
            }
        };

        AnalyticsService service = new AnalyticsService(queryPort, clock);
        AnalyticsService.AnalyticsSummary summary = service.summarize(ownerId, from, to, "UTC");

        assertThat(summary.tasksCreated()).isEqualTo(2);
        assertThat(summary.tasksCompleted()).isEqualTo(2);
        assertThat(summary.tasksDueInRange()).isEqualTo(3);
        assertThat(summary.tasksDueCompletedByEnd()).isEqualTo(1);
        assertThat(summary.completionRateAvailable()).isTrue();
        assertThat(summary.completionRate()).isBetween(33.3, 33.4);
        assertThat(summary.overdueTasks()).isEqualTo(2);
    }

    @Test
    void marksCompletionRateUnavailableWhenNoTasksDueAndRejectsInvalidRanges() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T18:00:00Z"), ZoneOffset.UTC);
        AnalyticsQueryPort emptyPort = new AnalyticsQueryPort() {
            @Override
            public List<Task> findTasksForOwner(UUID ownerId) {
                return List.of();
            }

            @Override
            public List<TaskStatusEvent> findStatusEventsForOwnerUpTo(UUID ownerId, Instant endInclusive) {
                return List.of();
            }
        };
        AnalyticsService service = new AnalyticsService(emptyPort, clock);

        AnalyticsService.AnalyticsSummary summary = service.summarize(UUID.randomUUID(), null, null, "UTC");
        assertThat(summary.from()).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(summary.to()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(summary.completionRateAvailable()).isFalse();
        assertThat(summary.completionRate()).isNull();

        assertThatThrownBy(() -> service.summarize(
                UUID.randomUUID(), LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 15), "UTC"))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.VALIDATION);
    }
}
