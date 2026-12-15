package com.aitaskmanager.adapters.in.rest.auth;

import com.aitaskmanager.adapters.out.email.EmailOutboxDispatcher;
import com.aitaskmanager.application.auth.AuthenticationService;
import com.aitaskmanager.application.auth.AuthenticationService.LoginResult;
import com.aitaskmanager.bootstrap.security.AppSecurityProperties;
import com.aitaskmanager.domain.auth.User;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for registration, email verification, sign-in, refresh rotation, logout, and password reset.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final EmailOutboxDispatcher outboxDispatcher;
    private final AppSecurityProperties securityProperties;
    private final TransactionTemplate transactionTemplate;

    public AuthController(
            AuthenticationService authenticationService,
            EmailOutboxDispatcher outboxDispatcher,
            AppSecurityProperties securityProperties,
            TransactionTemplate transactionTemplate) {
        this.authenticationService = authenticationService;
        this.outboxDispatcher = outboxDispatcher;
        this.securityProperties = securityProperties;
        this.transactionTemplate = transactionTemplate;
    }

    @PostMapping("/register")
    public ResponseEntity<MessageResponse> register(@Valid @RequestBody RegisterRequest request) {
        String message = transactionTemplate.execute(status ->
                authenticationService.register(request.email(), request.password(), request.timeZone()));
        outboxDispatcher.dispatchPending();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new MessageResponse(message));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<MessageResponse> verifyEmail(@Valid @RequestBody TokenRequest request) {
        transactionTemplate.executeWithoutResult(status -> authenticationService.verifyEmail(request.token()));
        return ResponseEntity.ok(new MessageResponse("Email address verified. You may now sign in."));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<MessageResponse> resendVerification(
            @Valid @RequestBody EmailRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientKey(servletRequest);
        String message = transactionTemplate.execute(status ->
                authenticationService.resendVerification(request.email(), clientIp));
        outboxDispatcher.dispatchPending();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new MessageResponse(message));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthSessionResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientKey(servletRequest);
        LoginResult result = transactionTemplate.execute(status ->
                authenticationService.login(request.email(), request.password(), clientIp));
        ResponseCookie cookie = buildRefreshCookie(result.rawRefreshToken(),
                securityProperties.jwt().refreshTtl().toSeconds());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(toSessionResponse(result));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthSessionResponse> refresh(HttpServletRequest servletRequest) {
        String refreshToken = readRefreshCookie(servletRequest);
        LoginResult result = transactionTemplate.execute(status -> authenticationService.refresh(refreshToken));
        ResponseCookie cookie = buildRefreshCookie(result.rawRefreshToken(),
                securityProperties.jwt().refreshTtl().toSeconds());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(toSessionResponse(result));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
        String refreshToken = readRefreshCookie(servletRequest);
        transactionTemplate.executeWithoutResult(status -> authenticationService.logout(refreshToken));
        ResponseCookie cleared = buildRefreshCookie("", 0);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .build();
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<MessageResponse> requestPasswordReset(
            @Valid @RequestBody EmailRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientKey(servletRequest);
        String message = transactionTemplate.execute(status ->
                authenticationService.requestPasswordReset(request.email(), clientIp));
        outboxDispatcher.dispatchPending();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new MessageResponse(message));
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<MessageResponse> confirmPasswordReset(
            @Valid @RequestBody PasswordResetConfirmRequest request) {
        transactionTemplate.executeWithoutResult(status ->
                authenticationService.confirmPasswordReset(request.token(), request.newPassword()));
        return ResponseEntity.ok(new MessageResponse("Password updated. Please sign in with your new password."));
    }

    private AuthSessionResponse toSessionResponse(LoginResult result) {
        User u = result.session().user();
        return new AuthSessionResponse(
                result.session().accessToken(),
                result.session().expiresInSeconds(),
                new UserProfileResponse(u.id(), u.email(), u.timeZone(), u.emailVerifiedAt()));
    }

    private ResponseCookie buildRefreshCookie(String value, long maxAgeSeconds) {
        AppSecurityProperties.Cookie cfg = securityProperties.cookie();
        return ResponseCookie.from(cfg.name(), value)
                .httpOnly(true)
                .secure(cfg.secure())
                .sameSite(cfg.sameSite())
                .path(cfg.path())
                .maxAge(maxAgeSeconds)
                .build();
    }

    private String readRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String cookieName = securityProperties.cookie().name();
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String extractClientKey(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null ? "unknown" : remoteAddr;
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 12, max = 128) String password,
            @Size(max = 64) String timeZone) {
    }

    public record EmailRequest(@NotBlank @Email @Size(max = 320) String email) {
    }

    public record TokenRequest(@NotBlank @Size(min = 16, max = 256) String token) {
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 1, max = 128) String password) {
    }

    public record PasswordResetConfirmRequest(
            @NotBlank @Size(min = 16, max = 256) String token,
            @NotBlank @Size(min = 12, max = 128) String newPassword) {
    }

    public record MessageResponse(String message) {
    }

    public record UserProfileResponse(UUID id, String email, String timeZone, Instant emailVerifiedAt) {
    }

    public record AuthSessionResponse(String accessToken, long expiresInSeconds, UserProfileResponse user) {
    }
}
