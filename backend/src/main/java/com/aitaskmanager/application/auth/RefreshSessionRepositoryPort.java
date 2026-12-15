package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.RefreshSession;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshSessionRepositoryPort {

    RefreshSession save(RefreshSession session);

    Optional<RefreshSession> findByTokenHash(byte[] tokenHash);

    void revokeAllActiveByUserId(UUID userId, Instant revokedAt);
}
