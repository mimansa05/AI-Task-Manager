package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.RefreshSession;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.common.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Issues JWT access tokens and manages rotating, revocable opaque refresh sessions.
 */
public class TokenService {

    private final RefreshSessionRepositoryPort refreshSessionRepository;
    private final JwtTokenIssuerPort jwtTokenIssuer;
    private final Clock clock;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public TokenService(
            RefreshSessionRepositoryPort refreshSessionRepository,
            JwtTokenIssuerPort jwtTokenIssuer,
            Clock clock,
            Duration accessTtl,
            Duration refreshTtl) {
        this.refreshSessionRepository = refreshSessionRepository;
        this.jwtTokenIssuer = jwtTokenIssuer;
        this.clock = clock;
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
    }

    public IssuedSession issueSession(User user) {
        if (!user.isVerified()) {
            throw DomainException.forbidden("EMAIL_NOT_VERIFIED", "Verify your email address before signing in.");
        }
        Instant now = clock.instant();
        String rawRefreshToken = TokenHashing.generateRawToken();
        RefreshSession session = new RefreshSession(
                UUID.randomUUID(),
                user.id(),
                TokenHashing.sha256(rawRefreshToken),
                now.plus(refreshTtl),
                null,
                null,
                now);
        refreshSessionRepository.save(session);
        String accessToken = jwtTokenIssuer.issueAccessToken(user.id(), true, accessTtl);
        return new IssuedSession(accessToken, accessTtl.toSeconds(), rawRefreshToken, user);
    }

    public RotatedSession rotateRefreshSession(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw DomainException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh session is missing or invalid.");
        }
        Instant now = clock.instant();
        byte[] hash = TokenHashing.sha256(rawRefreshToken);
        RefreshSession existing = refreshSessionRepository.findByTokenHash(hash)
                .orElseThrow(() -> DomainException.unauthorized(
                        "INVALID_REFRESH_TOKEN", "Refresh session is invalid or expired."));

        if (existing.rotatedAt() != null || existing.revokedAt() != null) {
            // Replay of a previously rotated or revoked refresh token revokes all active sessions for safety.
            refreshSessionRepository.revokeAllActiveByUserId(existing.userId(), now);
            throw DomainException.unauthorized("REFRESH_TOKEN_REUSED", "Session is no longer valid. Sign in again.");
        }
        if (!existing.expiresAt().isAfter(now)) {
            throw DomainException.unauthorized("REFRESH_TOKEN_EXPIRED", "Session expired. Sign in again.");
        }

        RefreshSession rotatedOld = new RefreshSession(
                existing.id(),
                existing.userId(),
                existing.tokenHash(),
                existing.expiresAt(),
                now,
                now,
                existing.createdAt());
        refreshSessionRepository.save(rotatedOld);

        String nextRaw = TokenHashing.generateRawToken();
        RefreshSession next = new RefreshSession(
                UUID.randomUUID(),
                existing.userId(),
                TokenHashing.sha256(nextRaw),
                now.plus(refreshTtl),
                null,
                null,
                now);
        refreshSessionRepository.save(next);

        String accessToken = jwtTokenIssuer.issueAccessToken(existing.userId(), true, accessTtl);
        return new RotatedSession(existing.userId(), accessToken, accessTtl.toSeconds(), nextRaw);
    }

    public void revokeByRefreshToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        Instant now = clock.instant();
        refreshSessionRepository.findByTokenHash(TokenHashing.sha256(rawRefreshToken))
                .ifPresent(session -> {
                    if (session.revokedAt() == null) {
                        refreshSessionRepository.save(new RefreshSession(
                                session.id(),
                                session.userId(),
                                session.tokenHash(),
                                session.expiresAt(),
                                session.rotatedAt(),
                                now,
                                session.createdAt()));
                    }
                });
    }

    public void revokeAllForUser(UUID userId) {
        refreshSessionRepository.revokeAllActiveByUserId(userId, clock.instant());
    }

    public record IssuedSession(
            String accessToken,
            long expiresInSeconds,
            String rawRefreshToken,
            User user) {
    }

    public record RotatedSession(
            UUID userId,
            String accessToken,
            long expiresInSeconds,
            String rawRefreshToken) {
    }
}
