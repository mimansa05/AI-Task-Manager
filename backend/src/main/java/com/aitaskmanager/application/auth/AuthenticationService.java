package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.AuthToken;
import com.aitaskmanager.domain.auth.EmailMessageType;
import com.aitaskmanager.domain.auth.EmailOutbox;
import com.aitaskmanager.domain.auth.OutboxState;
import com.aitaskmanager.domain.auth.TokenPurpose;
import com.aitaskmanager.domain.auth.User;
import com.aitaskmanager.domain.common.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles account registration, email verification, sign-in, refresh, and password recovery.
 */
public class AuthenticationService {

    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 128;

    private static final String GENERIC_REGISTER_MSG =
            "If the email address is eligible, a verification link has been sent.";
    private static final String GENERIC_RESET_MSG =
            "If an account matches that email address, password reset instructions have been sent.";

    private final UserRepositoryPort userRepository;
    private final AuthTokenRepositoryPort authTokenRepository;
    private final RefreshSessionRepositoryPort refreshSessionRepository;
    private final EmailOutboxRepositoryPort emailOutboxRepository;
    private final PasswordHasherPort passwordHasher;
    private final OutboxPayloadCryptoPort payloadCrypto;
    private final TokenService tokenService;
    private final AuthRateLimiterPort rateLimiter;
    private final Clock clock;
    private final Duration verificationTtl;
    private final Duration resetTtl;
    private final String appBaseUrl;

    public AuthenticationService(
            UserRepositoryPort userRepository,
            AuthTokenRepositoryPort authTokenRepository,
            RefreshSessionRepositoryPort refreshSessionRepository,
            EmailOutboxRepositoryPort emailOutboxRepository,
            PasswordHasherPort passwordHasher,
            OutboxPayloadCryptoPort payloadCrypto,
            TokenService tokenService,
            AuthRateLimiterPort rateLimiter,
            Clock clock,
            Duration verificationTtl,
            Duration resetTtl,
            String appBaseUrl) {
        this.userRepository = userRepository;
        this.authTokenRepository = authTokenRepository;
        this.refreshSessionRepository = refreshSessionRepository;
        this.emailOutboxRepository = emailOutboxRepository;
        this.passwordHasher = passwordHasher;
        this.payloadCrypto = payloadCrypto;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.verificationTtl = verificationTtl;
        this.resetTtl = resetTtl;
        this.appBaseUrl = appBaseUrl;
    }

    public String register(String rawEmail, String rawPassword, String rawTimeZone) {
        String trimmedEmail = validateEmail(rawEmail);
        validatePassword(rawPassword, "password");
        String zone = validateTimeZone(rawTimeZone);
        String normalized = User.normalizeEmail(trimmedEmail);

        Optional<User> existing = userRepository.findByEmailNormalized(normalized);
        if (existing.isPresent()) {
            User user = existing.get();
            if (!user.isVerified()) {
                enqueueVerificationToken(user);
            }
            return GENERIC_REGISTER_MSG;
        }

        Instant now = clock.instant();
        User created = new User(
                UUID.randomUUID(),
                trimmedEmail,
                normalized,
                passwordHasher.hash(rawPassword),
                null,
                zone,
                now,
                now);
        userRepository.save(created);
        enqueueVerificationToken(created);
        return GENERIC_REGISTER_MSG;
    }

    public String resendVerification(String rawEmail, String clientKey) {
        rateLimiter.checkResetAllowed("resend:" + clientKey);
        String normalized = User.normalizeEmail(rawEmail);
        if (!normalized.isBlank()) {
            userRepository.findByEmailNormalized(normalized)
                    .filter(user -> !user.isVerified())
                    .ifPresent(this::enqueueVerificationToken);
        }
        return GENERIC_REGISTER_MSG;
    }

    public void verifyEmail(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw DomainException.validation("INVALID_VERIFICATION_TOKEN", "Verification link is invalid or expired.");
        }
        Instant now = clock.instant();
        byte[] hash = TokenHashing.sha256(rawToken.trim());
        AuthToken token = authTokenRepository.findByTokenHashAndPurpose(hash, TokenPurpose.EMAIL_VERIFICATION)
                .orElseThrow(() -> DomainException.validation(
                        "INVALID_VERIFICATION_TOKEN", "Verification link is invalid or expired."));
        if (!token.isUsableAt(now)) {
            throw DomainException.validation(
                    "INVALID_VERIFICATION_TOKEN", "Verification link is invalid or expired.");
        }

        authTokenRepository.save(new AuthToken(
                token.id(),
                token.userId(),
                token.purpose(),
                token.tokenHash(),
                token.expiresAt(),
                now,
                token.createdAt()));
        authTokenRepository.invalidateOutstandingByUserIdAndPurpose(
                token.userId(), TokenPurpose.EMAIL_VERIFICATION, now);

        User user = userRepository.findById(token.userId())
                .orElseThrow(() -> DomainException.validation(
                        "INVALID_VERIFICATION_TOKEN", "Verification link is invalid or expired."));
        if (!user.isVerified()) {
            userRepository.save(new User(
                    user.id(),
                    user.email(),
                    user.emailNormalized(),
                    user.passwordHash(),
                    now,
                    user.timeZone(),
                    user.createdAt(),
                    now));
        }
    }

    public LoginResult login(String rawEmail, String rawPassword, String clientKey) {
        String normalized = User.normalizeEmail(rawEmail);
        String rateKey = clientKey + ":" + normalized;
        rateLimiter.checkLoginAllowed(rateKey);

        Optional<User> found = userRepository.findByEmailNormalized(normalized);
        if (found.isEmpty() || rawPassword == null
                || !passwordHasher.matches(rawPassword, found.get().passwordHash())) {
            rateLimiter.recordLoginFailure(rateKey);
            throw DomainException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password.");
        }

        User user = found.get();
        if (!user.isVerified()) {
            throw DomainException.forbidden(
                    "EMAIL_NOT_VERIFIED",
                    "Verify your email address before signing in.");
        }

        rateLimiter.clearLoginFailures(rateKey);
        TokenService.IssuedSession issued = tokenService.issueSession(user);
        return new LoginResult(
                new SessionView(issued.accessToken(), issued.expiresInSeconds(), user),
                issued.rawRefreshToken());
    }

    public LoginResult refresh(String rawRefreshToken) {
        TokenService.RotatedSession rotated = tokenService.rotateRefreshSession(rawRefreshToken);
        User user = userRepository.findById(rotated.userId())
                .filter(User::isVerified)
                .orElseThrow(() -> DomainException.unauthorized(
                        "INVALID_REFRESH_TOKEN", "Account is unavailable."));
        return new LoginResult(
                new SessionView(rotated.accessToken(), rotated.expiresInSeconds(), user),
                rotated.rawRefreshToken());
    }

    public void logout(String rawRefreshToken) {
        tokenService.revokeByRefreshToken(rawRefreshToken);
    }

    public String requestPasswordReset(String rawEmail, String clientKey) {
        String trimmedEmail = validateEmail(rawEmail);
        String normalized = User.normalizeEmail(trimmedEmail);
        rateLimiter.checkResetAllowed(clientKey + ":" + normalized);

        userRepository.findByEmailNormalized(normalized).ifPresent(user -> {
            Instant now = clock.instant();
            authTokenRepository.invalidateOutstandingByUserIdAndPurpose(
                    user.id(), TokenPurpose.PASSWORD_RESET, now);

            String rawToken = TokenHashing.generateRawToken();
            UUID tokenId = UUID.randomUUID();
            authTokenRepository.save(new AuthToken(
                    tokenId,
                    user.id(),
                    TokenPurpose.PASSWORD_RESET,
                    TokenHashing.sha256(rawToken),
                    now.plus(resetTtl),
                    null,
                    now));

            String link = appBaseUrl + "/reset-password?token=" + rawToken;
            String body = "Reset your AI Task Manager password:\n" + link
                    + "\nThis single-use link expires in 1 hour.";
            queueEmail(user, null, EmailMessageType.PASSWORD_RESET, "pwd-reset:" + tokenId,
                    "Reset your AI Task Manager password", body);
        });

        return GENERIC_RESET_MSG;
    }

    public void confirmPasswordReset(String rawToken, String newPassword) {
        validatePassword(newPassword, "newPassword");
        if (rawToken == null || rawToken.isBlank()) {
            throw DomainException.validation(
                    "INVALID_OR_EXPIRED_TOKEN",
                    "Password reset link is invalid or expired. Request a new link.");
        }
        Instant now = clock.instant();
        byte[] hash = TokenHashing.sha256(rawToken.trim());
        AuthToken token = authTokenRepository.findByTokenHashAndPurpose(hash, TokenPurpose.PASSWORD_RESET)
                .orElseThrow(() -> DomainException.validation(
                        "INVALID_OR_EXPIRED_TOKEN",
                        "Password reset link is invalid or expired. Request a new link."));
        if (!token.isUsableAt(now)) {
            throw DomainException.validation(
                    "INVALID_OR_EXPIRED_TOKEN",
                    "Password reset link is invalid or expired. Request a new link.");
        }

        User user = userRepository.findById(token.userId())
                .orElseThrow(() -> DomainException.validation(
                        "INVALID_OR_EXPIRED_TOKEN",
                        "Password reset link is invalid or expired. Request a new link."));

        authTokenRepository.save(new AuthToken(
                token.id(),
                token.userId(),
                token.purpose(),
                token.tokenHash(),
                token.expiresAt(),
                now,
                token.createdAt()));
        authTokenRepository.invalidateOutstandingByUserIdAndPurpose(
                user.id(), TokenPurpose.PASSWORD_RESET, now);
        refreshSessionRepository.revokeAllActiveByUserId(user.id(), now);

        userRepository.save(new User(
                user.id(),
                user.email(),
                user.emailNormalized(),
                passwordHasher.hash(newPassword),
                user.emailVerifiedAt(),
                user.timeZone(),
                user.createdAt(),
                now));
    }

    public User getCurrentUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> DomainException.unauthorized("USER_NOT_FOUND", "Authenticated user not found."));
    }

    public User updateTimeZone(UUID userId, String rawTimeZone) {
        String zone = validateTimeZone(rawTimeZone);
        User user = getCurrentUser(userId);
        User updated = new User(
                user.id(),
                user.email(),
                user.emailNormalized(),
                user.passwordHash(),
                user.emailVerifiedAt(),
                zone,
                user.createdAt(),
                clock.instant());
        return userRepository.save(updated);
    }

    private void enqueueVerificationToken(User user) {
        Instant now = clock.instant();
        authTokenRepository.invalidateOutstandingByUserIdAndPurpose(
                user.id(), TokenPurpose.EMAIL_VERIFICATION, now);

        String rawToken = TokenHashing.generateRawToken();
        UUID tokenId = UUID.randomUUID();
        authTokenRepository.save(new AuthToken(
                tokenId,
                user.id(),
                TokenPurpose.EMAIL_VERIFICATION,
                TokenHashing.sha256(rawToken),
                now.plus(verificationTtl),
                null,
                now));

        String link = appBaseUrl + "/verify-email?token=" + rawToken;
        String body = "Verify your AI Task Manager email address:\n" + link
                + "\nThis single-use link expires in 24 hours.";
        queueEmail(user, null, EmailMessageType.EMAIL_VERIFICATION, "verify:" + tokenId,
                "Verify your AI Task Manager account", body);
    }

    private void queueEmail(
            User user,
            UUID taskId,
            EmailMessageType messageType,
            String dedupeKey,
            String subject,
            String body) {
        if (emailOutboxRepository.existsByDedupeKey(dedupeKey)) {
            return;
        }
        Instant now = clock.instant();
        String serialized = user.email() + "\n" + subject + "\n" + body;
        EmailOutbox outbox = new EmailOutbox(
                UUID.randomUUID(),
                user.id(),
                taskId,
                messageType,
                dedupeKey,
                payloadCrypto.encrypt(serialized),
                OutboxState.PENDING,
                0,
                now,
                null,
                null,
                now);
        emailOutboxRepository.save(outbox);
    }

    private String validateEmail(String rawEmail) {
        if (rawEmail == null) {
            throw DomainException.validation("VALIDATION_ERROR", "Valid email address is required.",
                    Map.of("email", "Email address is required."));
        }
        String trimmed = rawEmail.trim();
        if (trimmed.isEmpty() || trimmed.length() > 320 || !trimmed.contains("@")
                || trimmed.startsWith("@") || trimmed.endsWith("@") || trimmed.contains(" ")) {
            throw DomainException.validation("VALIDATION_ERROR", "Valid email address is required.",
                    Map.of("email", "Enter a valid email address."));
        }
        return trimmed;
    }

    private void validatePassword(String rawPassword, String fieldName) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH
                || rawPassword.length() > MAX_PASSWORD_LENGTH) {
            throw DomainException.validation("VALIDATION_ERROR", "Password does not meet length requirements.",
                    Map.of(fieldName, "Password must be between 12 and 128 characters."));
        }
    }

    private String validateTimeZone(String rawTimeZone) {
        if (rawTimeZone == null || rawTimeZone.isBlank()) {
            return "UTC";
        }
        String trimmed = rawTimeZone.trim();
        if (trimmed.length() > 64) {
            throw DomainException.validation("VALIDATION_ERROR", "Invalid time zone.",
                    Map.of("timeZone", "Time zone must be at most 64 characters."));
        }
        try {
            return ZoneId.of(trimmed).getId();
        } catch (Exception ex) {
            throw DomainException.validation("VALIDATION_ERROR", "Invalid time zone.",
                    Map.of("timeZone", "Specify a valid IANA time zone."));
        }
    }

    public record SessionView(String accessToken, long expiresInSeconds, User user) {
    }

    public record LoginResult(SessionView session, String rawRefreshToken) {
    }
}
