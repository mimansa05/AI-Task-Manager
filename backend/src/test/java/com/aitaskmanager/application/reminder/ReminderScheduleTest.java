package com.aitaskmanager.application.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.domain.reminder.ReminderKind;
import com.aitaskmanager.domain.reminder.ReminderSchedule;
import com.aitaskmanager.domain.reminder.ReminderState;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReminderScheduleTest {

    private Clock clock;
    private InMemoryReminderRepo reminderRepo;
    private ReminderScheduleService service;
    private UUID ownerId;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
        reminderRepo = new InMemoryReminderRepo();
        service = new ReminderScheduleService(reminderRepo, clock);
        ownerId = UUID.randomUUID();
    }

    @Test
    void schedulesBothRemindersWhenDeadlineIsMoreThan24HoursAwayUsingLocalZoneInstant() {
        Instant due = ZonedDateTime.of(2026, 12, 18, 9, 0, 0, 0, ZoneId.of("America/New_York")).toInstant();
        Task task = sampleTask(due, "America/New_York", TaskStatus.TO_DO);

        service.onTaskCreated(task);

        List<ReminderSchedule> active = reminderRepo.findActiveByTask(task.id());
        assertThat(active).hasSize(2);
        assertThat(active).extracting(ReminderSchedule::kind)
                .containsExactlyInAnyOrder(ReminderKind.BEFORE_24_HOURS, ReminderKind.AT_DEADLINE);
        assertThat(active).filteredOn(r -> r.kind() == ReminderKind.BEFORE_24_HOURS)
                .first().extracting(ReminderSchedule::scheduledAt)
                .isEqualTo(due.minusSeconds(24 * 3600));
    }

    @Test
    void schedulesOnlyAtDeadlineWhenCreatedLessThan24HoursBeforeDeadline() {
        Instant due = clock.instant().plusSeconds(6 * 3600);
        Task task = sampleTask(due, "UTC", TaskStatus.IN_PROGRESS);

        service.onTaskCreated(task);

        List<ReminderSchedule> active = reminderRepo.findActiveByTask(task.id());
        assertThat(active).hasSize(1);
        assertThat(active.getFirst().kind()).isEqualTo(ReminderKind.AT_DEADLINE);
    }

    @Test
    void skipsPastDeadlinesAndCancelsOnCompletionAndEdits() {
        Instant pastDue = clock.instant().minusSeconds(60);
        service.onTaskCreated(sampleTask(pastDue, "UTC", TaskStatus.TO_DO));
        assertThat(reminderRepo.items).isEmpty();

        Instant due1 = clock.instant().plusSeconds(48 * 3600);
        Task created = sampleTask(due1, "UTC", TaskStatus.TO_DO);
        service.onTaskCreated(created);
        assertThat(reminderRepo.findActiveByTask(created.id())).hasSize(2);

        Instant due2 = clock.instant().plusSeconds(72 * 3600);
        Task edited = new Task(created.id(), ownerId, null, created.title(), null, due2, "UTC",
                TaskPriority.HIGH, TaskStatus.TO_DO, null, created.createdAt(), clock.instant(), 1);
        service.onTaskUpdated(created, edited);

        assertThat(reminderRepo.findActiveByTask(created.id()))
                .hasSize(2)
                .allMatch(r -> r.deadlineGeneration() == 2);

        Task completed = new Task(created.id(), ownerId, null, created.title(), null, due2, "UTC",
                TaskPriority.HIGH, TaskStatus.DONE, clock.instant(), created.createdAt(), clock.instant(), 2);
        service.onTaskUpdated(edited, completed);
        assertThat(reminderRepo.findActiveByTask(created.id())).isEmpty();
    }

    private Task sampleTask(Instant dueAt, String zone, TaskStatus status) {
        Instant now = clock.instant();
        return new Task(UUID.randomUUID(), ownerId, null, "Deadline task", null, dueAt, zone,
                TaskPriority.MEDIUM, status, null, now, now, 0);
    }

    static final class InMemoryReminderRepo implements ReminderScheduleRepositoryPort {
        final List<ReminderSchedule> items = new ArrayList<>();

        @Override
        public ReminderSchedule save(ReminderSchedule schedule) {
            items.removeIf(r -> r.id().equals(schedule.id()));
            items.add(schedule);
            return schedule;
        }

        @Override
        public Optional<ReminderSchedule> findById(UUID id) {
            return items.stream().filter(r -> r.id().equals(id)).findFirst();
        }

        @Override
        public int findMaxGenerationForTask(UUID taskId) {
            return items.stream()
                    .filter(r -> r.taskId().equals(taskId))
                    .mapToInt(ReminderSchedule::deadlineGeneration)
                    .max()
                    .orElse(0);
        }

        @Override
        public void cancelPendingForTask(UUID ownerId, UUID taskId) {
            for (int i = 0; i < items.size(); i++) {
                ReminderSchedule r = items.get(i);
                if (r.ownerId().equals(ownerId) && r.taskId().equals(taskId)
                        && (r.state() == ReminderState.PENDING || r.state() == ReminderState.CLAIMED)) {
                    items.set(i, new ReminderSchedule(
                            r.id(), r.ownerId(), r.taskId(), r.deadlineGeneration(), r.kind(),
                            r.scheduledAt(), ReminderState.CANCELLED, null, r.attemptCount(),
                            r.lastErrorCode(), r.createdAt()));
                }
            }
        }

        @Override
        public List<ReminderSchedule> claimDueReminders(Instant now, Instant leaseUntil, int batchSize) {
            return List.of();
        }

        List<ReminderSchedule> findActiveByTask(UUID taskId) {
            return items.stream()
                    .filter(r -> r.taskId().equals(taskId) && r.state() == ReminderState.PENDING)
                    .toList();
        }
    }
}
