package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.ReminderScheduleEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataReminderScheduleRepository extends JpaRepository<ReminderScheduleEntity, UUID> {

    @Query("select coalesce(max(r.deadlineGeneration), 0) from ReminderScheduleEntity r where r.taskId = :taskId")
    int findMaxGenerationForTask(@Param("taskId") UUID taskId);

    @Modifying
    @Query("update ReminderScheduleEntity r set r.state = 'CANCELLED', r.leaseUntil = null "
            + "where r.ownerId = :ownerId and r.taskId = :taskId and r.state in ('PENDING', 'CLAIMED')")
    int cancelPendingForTask(@Param("ownerId") UUID ownerId, @Param("taskId") UUID taskId);

    @Query(value = """
            SELECT * FROM reminder_schedule
            WHERE scheduled_at <= :now
              AND (state = 'PENDING' OR (state = 'CLAIMED' AND lease_until <= :now))
            ORDER BY scheduled_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<ReminderScheduleEntity> findAndLockDueReminders(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize);
}
