package com.aitaskmanager.application.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.domain.auth.AuthToken;
import com.aitaskmanager.domain.auth.EmailMessageType;
import com.aitaskmanager.domain.auth.EmailOutbox;
import com.aitaskmanager.domain.auth.OutboxState;
import com.aitaskmanager.domain.auth.RefreshSession;
import com.aitaskmanager.domain.auth.TokenPurpose;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.common.ErrorCategory;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthenticationUseCaseTest {

    private MutableClock clock;
    private InMemoryUserRepo userRepo;
    private InMemoryAuthTokenRepo tokenRepo;
    private InMemoryRefreshSessionRepo refreshRepo;
    private InMemoryOutboxRepo outboxRepo;
    private AuthenticationService authService;
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-15T10:00:00Z"));
        userRepo = new InMemoryUserRepo();
        tokenRepo = new InMemoryAuthTokenRepo();
        refreshRepo = new InMemoryRefreshSessionRepo();
        outboxRepo = new InMemoryOutboxRepo();

        PasswordHasherPort hasher = new PasswordHasherPort() {
            @Override
            public String hash(String rawPassword) {
                return "ARGON2ID$" + rawPassword;
            }

            @Override
            public boolean matches(String rawPassword, String encodedHash) {
                return ("ARGON2ID$" + rawPassword).equals(encodedHash);
            }
        };
        OutboxPayloadCryptoPort crypto = new OutboxPayloadCryptoPort() {
            @Override
            public byte[] encrypt(String plaintext) {
                return plaintext.getBytes(StandardCharsets.UTF_8);
            }

            @Override
            public String decrypt(byte[] ciphertext) {
                return new String(ciphertext, StandardCharsets.UTF_8);
            }
        };
        AuthRateLimiterPort rateLimiter = new InMemoryAuthRateLimiter(clock, 10, Duration.ofMinutes(15),
                5, Duration.ofMinutes(15));

        tokenService = new TokenService(
                refreshRepo,
                (userId, verified, ttl) -> "jwt-" + userId + "-" + verified,
                clock,
                Duration.ofMinutes(15),
                Duration.ofDays(7));

        authService = new AuthenticationService(
                userRepo,
                tokenRepo,
                refreshRepo,
                outboxRepo,
                hasher,
                crypto,
                tokenService,
                rateLimiter,
                clock,
                Duration.ofHours(24),
                Duration.ofHours(1),
                "https://app.example.com");
    }

    @Test
    void registersWithNormalizedEmailAndRejectsUnverifiedLogin() {
        String message = authService.register(
                "  Alice.Smith@Example.COM ", "correct-horse-battery", "America/New_York");
        assertThat(message).contains("verification");

        User saved = userRepo.findByEmailNormalized("alice.smith@example.com").orElseThrow();
        assertThat(saved.email()).isEqualTo("Alice.Smith@Example.COM");
        assertThat(saved.emailVerifiedAt()).isNull();
        assertThat(saved.timeZone()).isEqualTo("America/New_York");
        assertThat(saved.passwordHash()).startsWith("ARGON2ID$");
        assertThat(outboxRepo.items).hasSize(1);
        assertThat(outboxRepo.items.getFirst().messageType()).isEqualTo(EmailMessageType.EMAIL_VERIFICATION);

        assertThatThrownBy(() -> authService.login("alice.smith@example.com", "correct-horse-battery", "127.0.0.1"))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.FORBIDDEN);
    }

    @Test
    void duplicateRegistrationDoesNotDiscloseAccountOrOverwriteVerifiedUser() {
        authService.register("alice@example.com", "correct-horse-battery", "UTC");
        String token = extractTokenFromLatestOutbox();
        authService.verifyEmail(token);

        String duplicateMessage = authService.register("ALICE@example.com", "different-password-123", "UTC");
        assertThat(duplicateMessage).contains("verification");
        assertThat(userRepo.users).hasSize(1);
        User existing = userRepo.findByEmailNormalized("alice@example.com").orElseThrow();
        assertThat(existing.passwordHash()).isEqualTo("ARGON2ID$correct-horse-battery");
    }

    @Test
    void verificationTokenIsSingleUseAndExpiring() {
        authService.register("bob@example.com", "correct-horse-battery", "UTC");
        String token = extractTokenFromLatestOutbox();

        authService.verifyEmail(token);
        assertThat(userRepo.findByEmailNormalized("bob@example.com").orElseThrow().isVerified()).isTrue();

        assertThatThrownBy(() -> authService.verifyEmail(token))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.VALIDATION);

        authService.register("carol@example.com", "correct-horse-battery", "UTC");
        String expiredToken = extractTokenFromLatestOutbox();
        clock.advance(Duration.ofHours(25));

        assertThatThrownBy(() -> authService.verifyEmail(expiredToken))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.VALIDATION);
    }

    @Test
    void passwordResetReturnsIdenticalResponseForUnknownEmailAndRevokesSessionsOnConfirm() {
        String unknownResp = authService.requestPasswordReset("nobody@example.com", "127.0.0.1");

        authService.register("alice@example.com", "correct-horse-battery", "UTC");
        authService.verifyEmail(extractTokenFromLatestOutbox());
        AuthenticationService.LoginResult loginResult =
                authService.login("alice@example.com", "correct-horse-battery", "127.0.0.1");

        String knownResp = authService.requestPasswordReset("alice@example.com", "127.0.0.1");
        assertThat(knownResp).isEqualTo(unknownResp);

        String resetToken = extractTokenFromLatestOutbox();
        authService.confirmPasswordReset(resetToken, "new-correct-horse-battery");

        assertThatThrownBy(() -> tokenService.rotateRefreshSession(loginResult.rawRefreshToken()))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.UNAUTHORIZED);

        assertThatThrownBy(() -> authService.confirmPasswordReset(resetToken, "another-password-123"))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.VALIDATION);

        AuthenticationService.LoginResult newLogin =
                authService.login("alice@example.com", "new-correct-horse-battery", "127.0.0.1");
        assertThat(newLogin.session().accessToken()).isNotBlank();
    }

    private String extractTokenFromLatestOutbox() {
        EmailOutbox latest = outboxRepo.items.getLast();
        String payload = new String(latest.protectedPayload(), StandardCharsets.UTF_8);
        int idx = payload.indexOf("token=");
        int end = payload.indexOf('\n', idx);
        return end > idx ? payload.substring(idx + 6, end).trim() : payload.substring(idx + 6).trim();
    }

    static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    static final class InMemoryUserRepo implements UserRepositoryPort {
        final Map<UUID, User> users = new HashMap<>();

        @Override
        public Optional<User> findById(UUID id) {
            return Optional.ofNullable(users.get(id));
        }

        @Override
        public Optional<User> findByEmailNormalized(String emailNormalized) {
            return users.values().stream()
                    .filter(u -> u.emailNormalized().equals(emailNormalized))
                    .findFirst();
        }

        @Override
        public User save(User user) {
            users.put(user.id(), user);
            return user;
        }
    }

    static final class InMemoryAuthTokenRepo implements AuthTokenRepositoryPort {
        final List<AuthToken> tokens = new ArrayList<>();

        @Override
        public AuthToken save(AuthToken token) {
            tokens.removeIf(t -> t.id().equals(token.id()));
            tokens.add(token);
            return token;
        }

        @Override
        public Optional<AuthToken> findByTokenHashAndPurpose(byte[] tokenHash, TokenPurpose purpose) {
            return tokens.stream()
                    .filter(t -> t.purpose() == purpose && MessageDigest.isEqual(t.tokenHash(), tokenHash))
                    .findFirst();
        }

        @Override
        public void invalidateOutstandingByUserIdAndPurpose(UUID userId, TokenPurpose purpose, Instant consumedAt) {
            for (int i = 0; i < tokens.size(); i++) {
                AuthToken t = tokens.get(i);
                if (t.userId().equals(userId) && t.purpose() == purpose && t.consumedAt() == null) {
                    tokens.set(i, new AuthToken(
                            t.id(), t.userId(), t.purpose(), t.tokenHash(), t.expiresAt(), consumedAt, t.createdAt()));
                }
            }
        }
    }

    static final class InMemoryRefreshSessionRepo implements RefreshSessionRepositoryPort {
        final List<RefreshSession> sessions = new ArrayList<>();

        @Override
        public RefreshSession save(RefreshSession session) {
            sessions.removeIf(s -> s.id().equals(session.id()));
            sessions.add(session);
            return session;
        }

        @Override
        public Optional<RefreshSession> findByTokenHash(byte[] tokenHash) {
            return sessions.stream()
                    .filter(s -> Arrays.equals(s.tokenHash(), tokenHash))
                    .findFirst();
        }

        @Override
        public void revokeAllActiveByUserId(UUID userId, Instant revokedAt) {
            for (int i = 0; i < sessions.size(); i++) {
                RefreshSession s = sessions.get(i);
                if (s.userId().equals(userId) && s.revokedAt() == null) {
                    sessions.set(i, new RefreshSession(
                            s.id(), s.userId(), s.tokenHash(), s.expiresAt(), s.rotatedAt(), revokedAt, s.createdAt()));
                }
            }
        }
    }

    static final class InMemoryOutboxRepo implements EmailOutboxRepositoryPort {
        final List<EmailOutbox> items = new ArrayList<>();

        @Override
        public EmailOutbox save(EmailOutbox entry) {
            items.removeIf(e -> e.id().equals(entry.id()));
            items.add(entry);
            return entry;
        }

        @Override
        public boolean existsByDedupeKey(String dedupeKey) {
            return items.stream().anyMatch(e -> e.dedupeKey().equals(dedupeKey));
        }

        @Override
        public List<EmailOutbox> claimDueEntries(Instant now, int batchSize) {
            return items.stream()
                    .filter(e -> e.state() == OutboxState.PENDING && !e.nextAttemptAt().isAfter(now))
                    .limit(batchSize)
                    .toList();
        }
    }
}
