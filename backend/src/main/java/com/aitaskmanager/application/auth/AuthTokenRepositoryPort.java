package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.AuthToken;
import com.aitaskmanager.domain.auth.TokenPurpose;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AuthTokenRepositoryPort {

    AuthToken save(AuthToken token);

    Optional<AuthToken> findByTokenHashAndPurpose(byte[] tokenHash, TokenPurpose purpose);

    void invalidateOutstandingByUserIdAndPurpose(UUID userId, TokenPurpose purpose, Instant consumedAt);
}
