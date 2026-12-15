package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.EmailOutboxEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataEmailOutboxRepository extends JpaRepository<EmailOutboxEntity, UUID> {

    boolean existsByDedupeKey(String dedupeKey);

    @Query(value = """
            SELECT * FROM email_outbox
            WHERE state = 'PENDING' AND next_attempt_at <= :now
            ORDER BY next_attempt_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<EmailOutboxEntity> findAndLockDueEntries(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize);
}
