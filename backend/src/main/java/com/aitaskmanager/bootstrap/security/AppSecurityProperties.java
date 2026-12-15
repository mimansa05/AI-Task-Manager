package com.aitaskmanager.bootstrap.security;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized security configuration properties for JWTs, tokens, cookies, and rate limits.
 */
@ConfigurationProperties(prefix = "app.security")
public record AppSecurityProperties(
        Jwt jwt,
        Tokens tokens,
        Cookie cookie,
        List<String> allowedOrigins,
        RateLimit rateLimit) {

    public record Jwt(
            String secret,
            String issuer,
            String audience,
            Duration accessTtl,
            Duration refreshTtl) {
    }

    public record Tokens(
            Duration emailVerificationTtl,
            Duration passwordResetTtl) {
    }

    public record Cookie(
            String name,
            boolean secure,
            String sameSite,
            String path) {
    }

    public record RateLimit(
            int loginMaxAttempts,
            Duration loginWindow,
            int resetMaxAttempts,
            Duration resetWindow) {
    }
}
