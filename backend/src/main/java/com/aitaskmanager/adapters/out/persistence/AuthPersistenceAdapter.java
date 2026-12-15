package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.AuthTokenEntity;
import com.aitaskmanager.adapters.out.persistence.entity.EmailOutboxEntity;
import com.aitaskmanager.adapters.out.persistence.entity.RefreshSessionEntity;
import com.aitaskmanager.adapters.out.persistence.entity.UserEntity;
import com.aitaskmanager.application.auth.AuthTokenRepositoryPort;
import com.aitaskmanager.application.auth.EmailOutboxRepositoryPort;
import com.aitaskmanager.application.auth.RefreshSessionRepositoryPort;
import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.domain.auth.AuthToken;
import com.aitaskmanager.domain.auth.EmailOutbox;
import com.aitaskmanager.domain.auth.OutboxState;
import com.aitaskmanager.domain.auth.RefreshSession;
import com.aitaskmanager.domain.auth.TokenPurpose;
import com.aitaskmanager.domain.auth.User;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence adapters for identity, token, refresh-session, and transactional outbox ports.
 */
@Repository
public class AuthPersistenceAdapter implements
        UserRepositoryPort,
        AuthTokenRepositoryPort,
        RefreshSessionRepositoryPort,
        EmailOutboxRepositoryPort {

    private final SpringDataUserRepository userRepository;
    private final SpringDataAuthTokenRepository authTokenRepository;
    private final SpringDataRefreshSessionRepository refreshSessionRepository;
    private final SpringDataEmailOutboxRepository emailOutboxRepository;

    public AuthPersistenceAdapter(
            SpringDataUserRepository userRepository,
            SpringDataAuthTokenRepository authTokenRepository,
            SpringDataRefreshSessionRepository refreshSessionRepository,
            SpringDataEmailOutboxRepository emailOutboxRepository) {
        this.userRepository = userRepository;
        this.authTokenRepository = authTokenRepository;
        this.refreshSessionRepository = refreshSessionRepository;
        this.emailOutboxRepository = emailOutboxRepository;
    }

    @Override
    public Optional<User> findById(UUID id) {
        return userRepository.findById(id).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmailNormalized(String emailNormalized) {
        return userRepository.findByEmailNormalized(emailNormalized).map(UserEntity::toDomain);
    }

    @Override
    public User save(User user) {
        return userRepository.save(UserEntity.fromDomain(user)).toDomain();
    }

    @Override
    public AuthToken save(AuthToken token) {
        return authTokenRepository.save(AuthTokenEntity.fromDomain(token)).toDomain();
    }

    @Override
    public Optional<AuthToken> findByTokenHashAndPurpose(byte[] tokenHash, TokenPurpose purpose) {
        return authTokenRepository.findByTokenHashAndPurpose(tokenHash, purpose)
                .map(AuthTokenEntity::toDomain);
    }

    @Override
    public void invalidateOutstandingByUserIdAndPurpose(UUID userId, TokenPurpose purpose, Instant consumedAt) {
        authTokenRepository.invalidateOutstanding(userId, purpose, consumedAt);
    }

    @Override
    public RefreshSession save(RefreshSession session) {
        return refreshSessionRepository.save(RefreshSessionEntity.fromDomain(session)).toDomain();
    }

    @Override
    public Optional<RefreshSession> findByTokenHash(byte[] tokenHash) {
        return refreshSessionRepository.findByTokenHash(tokenHash).map(RefreshSessionEntity::toDomain);
    }

    @Override
    public void revokeAllActiveByUserId(UUID userId, Instant revokedAt) {
        refreshSessionRepository.revokeAllActiveByUserId(userId, revokedAt);
    }

    @Override
    public EmailOutbox save(EmailOutbox entry) {
        return emailOutboxRepository.save(EmailOutboxEntity.fromDomain(entry)).toDomain();
    }

    @Override
    public boolean existsByDedupeKey(String dedupeKey) {
        return emailOutboxRepository.existsByDedupeKey(dedupeKey);
    }

    @Override
    @Transactional
    public List<EmailOutbox> claimDueEntries(Instant now, int batchSize) {
        List<EmailOutboxEntity> locked = emailOutboxRepository.findAndLockDueEntries(now, batchSize);
        List<EmailOutbox> claimed = new ArrayList<>(locked.size());
        for (EmailOutboxEntity entity : locked) {
            EmailOutbox d = entity.toDomain();
            EmailOutbox updated = new EmailOutbox(
                    d.id(),
                    d.ownerId(),
                    d.taskId(),
                    d.messageType(),
                    d.dedupeKey(),
                    d.protectedPayload(),
                    OutboxState.CLAIMED,
                    d.attemptCount(),
                    d.nextAttemptAt(),
                    d.sentAt(),
                    d.lastErrorCode(),
                    d.createdAt());
            claimed.add(emailOutboxRepository.save(EmailOutboxEntity.fromDomain(updated)).toDomain());
        }
        return claimed;
    }
}
