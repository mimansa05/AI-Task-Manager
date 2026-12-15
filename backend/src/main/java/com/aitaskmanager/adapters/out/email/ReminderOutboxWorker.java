package com.aitaskmanager.adapters.out.email;

import com.aitaskmanager.application.auth.EmailOutboxRepositoryPort;
import com.aitaskmanager.application.auth.OutboxPayloadCryptoPort;
import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.application.reminder.NotificationRepositoryPort;
import com.aitaskmanager.application.reminder.ReminderScheduleRepositoryPort;
import com.aitaskmanager.application.task.TaskRepositoryPort;
import com.aitaskmanager.bootstrap.observability.OperationalMetrics;
import com.aitaskmanager.domain.auth.EmailMessageType;
import com.aitaskmanager.domain.auth.EmailOutbox;
import com.aitaskmanager.domain.auth.OutboxState;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.reminder.ReminderKind;
import com.aitaskmanager.domain.reminder.ReminderSchedule;
import com.aitaskmanager.domain.reminder.ReminderState;
import com.aitaskmanager.domain.reminder.UserNotification;
import com.aitaskmanager.domain.task.Task;
import com.aitaskmanager.domain.task.TaskStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Claims due deadline reminders with PostgreSQL leases and atomically creates in-app and email deliveries.
 */
@Component
public class ReminderOutboxWorker {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z");

    private final ReminderScheduleRepositoryPort reminderRepository;
    private final NotificationRepositoryPort notificationRepository;
    private final TaskRepositoryPort taskRepository;
    private final UserRepositoryPort userRepository;
    private final EmailOutboxRepositoryPort emailOutboxRepository;
    private final OutboxPayloadCryptoPort payloadCrypto;
    private final EmailOutboxDispatcher outboxDispatcher;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final Duration leaseDuration;
    private final int batchSize;
    private final boolean workerEnabled;
    private final OperationalMetrics metrics;

    @Autowired
    public ReminderOutboxWorker(
            ReminderScheduleRepositoryPort reminderRepository,
            NotificationRepositoryPort notificationRepository,
            TaskRepositoryPort taskRepository,
            UserRepositoryPort userRepository,
            EmailOutboxRepositoryPort emailOutboxRepository,
            OutboxPayloadCryptoPort payloadCrypto,
            EmailOutboxDispatcher outboxDispatcher,
            TransactionTemplate transactionTemplate,
            Clock clock,
            @Value("${app.reminders.lease-duration:PT2M}") Duration leaseDuration,
            @Value("${app.reminders.batch-size:50}") int batchSize,
            @Value("${app.reminders.worker-enabled:true}") boolean workerEnabled,
            ObjectProvider<OperationalMetrics> metricsProvider) {
        this.reminderRepository = reminderRepository;
        this.notificationRepository = notificationRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.emailOutboxRepository = emailOutboxRepository;
        this.payloadCrypto = payloadCrypto;
        this.outboxDispatcher = outboxDispatcher;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.leaseDuration = leaseDuration;
        this.batchSize = batchSize;
        this.workerEnabled = workerEnabled;
        this.metrics = metricsProvider == null ? null : metricsProvider.getIfAvailable();
    }

    @Scheduled(fixedDelayString = "${app.reminders.poll-interval-ms:30000}")
    public void scheduledPoll() {
        if (!workerEnabled) {
            return;
        }
        processDueRemindersAt(clock.instant());
        outboxDispatcher.dispatchPending();
    }

    public int processDueRemindersAt(Instant now) {
        List<ReminderSchedule> claimed = reminderRepository.claimDueReminders(
                now, now.plus(leaseDuration), batchSize);
        int processed = 0;
        for (ReminderSchedule reminder : claimed) {
            Boolean delivered = transactionTemplate.execute(status -> deliverReminder(reminder, now));
            if (Boolean.TRUE.equals(delivered)) {
                processed++;
            }
        }
        return processed;
    }

    private boolean deliverReminder(ReminderSchedule reminder, Instant now) {
        Optional<Task> taskOpt = taskRepository.findByIdAndOwnerId(reminder.taskId(), reminder.ownerId());
        Optional<User> userOpt = userRepository.findById(reminder.ownerId());
        if (taskOpt.isEmpty() || userOpt.isEmpty()) {
            markState(reminder, ReminderState.CANCELLED, null);
            return false;
        }
        Task task = taskOpt.get();
        if (task.status() == TaskStatus.DONE || task.dueAt() == null) {
            markState(reminder, ReminderState.CANCELLED, null);
            return false;
        }

        if (!notificationRepository.existsByReminderId(reminder.id())) {
            notificationRepository.save(new UserNotification(
                    UUID.randomUUID(),
                    reminder.ownerId(),
                    task.id(),
                    reminder.id(),
                    now,
                    null));
        }

        String dedupeKey = "reminder:" + reminder.id();
        if (!emailOutboxRepository.existsByDedupeKey(dedupeKey)) {
            User user = userOpt.get();
            EmailMessageType messageType = reminder.kind() == ReminderKind.BEFORE_24_HOURS
                    ? EmailMessageType.REMINDER_BEFORE_24_HOURS
                    : EmailMessageType.REMINDER_AT_DEADLINE;
            String zoneId = task.dueTimeZone() != null ? task.dueTimeZone() : user.timeZone();
            String formattedDue = DATE_FORMAT.format(task.dueAt().atZone(ZoneId.of(zoneId)));
            String subject = reminder.kind() == ReminderKind.BEFORE_24_HOURS
                    ? "Upcoming task due in 24 hours: " + task.title()
                    : "Task deadline reached: " + task.title();
            String body = "Task: " + task.title() + "\nDue: " + formattedDue;
            String serialized = user.email() + "\n" + subject + "\n" + body;
            emailOutboxRepository.save(new EmailOutbox(
                    UUID.randomUUID(),
                    user.id(),
                    task.id(),
                    messageType,
                    dedupeKey,
                    payloadCrypto.encrypt(serialized),
                    OutboxState.PENDING,
                    0,
                    now,
                    null,
                    null,
                    now));
        }

        markState(reminder, ReminderState.SENT, null);
        if (metrics != null) {
            metrics.recordReminderDispatched(Duration.between(reminder.scheduledAt(), now));
        }
        return true;
    }

    private void markState(ReminderSchedule reminder, ReminderState state, String errorCode) {
        reminderRepository.save(new ReminderSchedule(
                reminder.id(),
                reminder.ownerId(),
                reminder.taskId(),
                reminder.deadlineGeneration(),
                reminder.kind(),
                reminder.scheduledAt(),
                state,
                null,
                reminder.attemptCount(),
                errorCode,
                reminder.createdAt()));
    }
}
