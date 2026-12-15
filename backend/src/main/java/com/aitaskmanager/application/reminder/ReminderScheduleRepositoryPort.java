package com.aitaskmanager.application.reminder;

import com.aitaskmanager.domain.reminder.ReminderSchedule;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReminderScheduleRepositoryPort {

    ReminderSchedule save(ReminderSchedule schedule);

    Optional<ReminderSchedule> findById(UUID id);

    int findMaxGenerationForTask(UUID taskId);

    void cancelPendingForTask(UUID ownerId, UUID taskId);

    List<ReminderSchedule> claimDueReminders(Instant now, Instant leaseUntil, int batchSize);
}
