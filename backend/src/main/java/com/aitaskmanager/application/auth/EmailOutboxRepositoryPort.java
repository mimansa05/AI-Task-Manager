package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.EmailOutbox;
import java.time.Instant;
import java.util.List;

public interface EmailOutboxRepositoryPort {

    EmailOutbox save(EmailOutbox entry);

    boolean existsByDedupeKey(String dedupeKey);

    List<EmailOutbox> claimDueEntries(Instant now, int batchSize);
}
