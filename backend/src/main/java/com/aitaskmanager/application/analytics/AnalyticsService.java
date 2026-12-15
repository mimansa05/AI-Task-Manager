package com.aitaskmanager.application.analytics;

import com.aitaskmanager.domain.board.TaskStatusEvent;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Computes owner-scoped productivity metrics directly from tasks and status events.
 */
public class AnalyticsService {

    public static final int DEFAULT_RANGE_DAYS = 30;
    public static final int MAX_RANGE_DAYS = 366;

    private final AnalyticsQueryPort queryPort;
    private final Clock clock;

    public AnalyticsService(AnalyticsQueryPort queryPort, Clock clock) {
        this.queryPort = queryPort;
        this.clock = clock;
    }

    public AnalyticsSummary summarize(UUID ownerId, LocalDate fromParam, LocalDate toParam, String rawZone) {
        ZoneId zone = parseZone(rawZone);
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock.withZone(zone));

        LocalDate to = toParam != null ? toParam : today;
        LocalDate from = fromParam != null ? fromParam : to.minusDays(DEFAULT_RANGE_DAYS - 1L);

        if (from.isAfter(to)) {
            throw DomainException.validation("INVALID_DATE_RANGE", "Start date must be on or before end date.");
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days > MAX_RANGE_DAYS) {
            throw DomainException.validation(
                    "DATE_RANGE_TOO_LARGE",
                    "Analytics date range cannot exceed 366 days.");
        }

        Instant rangeStart = from.atStartOfDay(zone).toInstant();
        Instant rangeEndExclusive = to.plusDays(1).atStartOfDay(zone).toInstant();
        Instant rangeEndInclusive = rangeEndExclusive.minusNanos(1);

        List<Task> tasks = queryPort.findTasksForOwner(ownerId);
        List<TaskStatusEvent> eventsUpToEnd = queryPort.findStatusEventsForOwnerUpTo(ownerId, rangeEndInclusive);

        Map<UUID, TaskStatus> statusAtRangeEnd = new HashMap<>();
        int tasksCompleted = 0;
        for (TaskStatusEvent event : eventsUpToEnd) {
            statusAtRangeEnd.put(event.taskId(), event.toStatus());
            if (event.toStatus() == TaskStatus.DONE
                    && !event.changedAt().isBefore(rangeStart)
                    && event.changedAt().isBefore(rangeEndExclusive)) {
                tasksCompleted++;
            }
        }

        int tasksCreated = 0;
        int tasksDueInRange = 0;
        int tasksDueCompletedByEnd = 0;
        int overdueTasks = 0;

        for (Task task : tasks) {
            if (!task.createdAt().isBefore(rangeStart) && task.createdAt().isBefore(rangeEndExclusive)) {
                tasksCreated++;
            }
            if (task.dueAt() != null
                    && !task.dueAt().isBefore(rangeStart)
                    && task.dueAt().isBefore(rangeEndExclusive)) {
                tasksDueInRange++;
                TaskStatus endStatus = statusAtRangeEnd.getOrDefault(task.id(), task.status());
                if (endStatus == TaskStatus.DONE) {
                    tasksDueCompletedByEnd++;
                }
                if (task.dueAt().isBefore(now) && task.status() != TaskStatus.DONE) {
                    overdueTasks++;
                }
            }
        }

        boolean rateAvailable = tasksDueInRange > 0;
        Double completionRate = rateAvailable
                ? Math.round((tasksDueCompletedByEnd * 1000.0) / tasksDueInRange) / 10.0
                : null;

        return new AnalyticsSummary(
                from,
                to,
                zone.getId(),
                tasksCreated,
                tasksCompleted,
                tasksDueInRange,
                tasksDueCompletedByEnd,
                completionRate,
                rateAvailable,
                overdueTasks);
    }

    private ZoneId parseZone(String rawZone) {
        if (rawZone == null || rawZone.isBlank()) {
            return ZoneId.of("UTC");
        }
        try {
            return ZoneId.of(rawZone.trim());
        } catch (Exception ex) {
            throw DomainException.validation("INVALID_TIME_ZONE", "Specify a valid IANA time zone.");
        }
    }

    public record AnalyticsSummary(
            LocalDate from,
            LocalDate to,
            String timeZone,
            int tasksCreated,
            int tasksCompleted,
            int tasksDueInRange,
            int tasksDueCompletedByEnd,
            Double completionRate,
            boolean completionRateAvailable,
            int overdueTasks) {
    }
}
