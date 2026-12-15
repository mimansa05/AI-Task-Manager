package com.aitaskmanager.bootstrap.config;

import com.aitaskmanager.application.auth.AuthRateLimiterPort;
import com.aitaskmanager.application.auth.AuthTokenRepositoryPort;
import com.aitaskmanager.application.auth.AuthenticationService;
import com.aitaskmanager.application.auth.EmailOutboxRepositoryPort;
import com.aitaskmanager.application.auth.InMemoryAuthRateLimiter;
import com.aitaskmanager.application.auth.JwtTokenIssuerPort;
import com.aitaskmanager.application.auth.OutboxPayloadCryptoPort;
import com.aitaskmanager.application.auth.PasswordHasherPort;
import com.aitaskmanager.application.auth.RefreshSessionRepositoryPort;
import com.aitaskmanager.application.auth.TokenService;
import com.aitaskmanager.application.auth.UserRepositoryPort;
import com.aitaskmanager.bootstrap.security.AppSecurityProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/**
 * Wires authentication application services to security, hashing, rate-limiting, and persistence ports.
 */
@Configuration
public class AuthConfiguration {

    @Bean
    public PasswordHasherPort passwordHasherPort(PasswordEncoder passwordEncoder) {
        return new PasswordHasherPort() {
            @Override
            public String hash(String rawPassword) {
                return passwordEncoder.encode(rawPassword);
            }

            @Override
            public boolean matches(String rawPassword, String encodedHash) {
                return passwordEncoder.matches(rawPassword, encodedHash);
            }
        };
    }

    @Bean
    public JwtTokenIssuerPort jwtTokenIssuerPort(
            JwtEncoder jwtEncoder,
            AppSecurityProperties properties,
            Clock clock) {
        return (userId, emailVerified, ttl) -> {
            Instant now = clock.instant();
            JwtClaimsSet claims = JwtClaimsSet.builder()
                    .issuer(properties.jwt().issuer())
                    .audience(List.of(properties.jwt().audience()))
                    .subject(userId.toString())
                    .issuedAt(now)
                    .notBefore(now)
                    .expiresAt(now.plus(ttl))
                    .claim("verified", emailVerified)
                    .build();
            return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                    .getTokenValue();
        };
    }

    @Bean
    public AuthRateLimiterPort authRateLimiterPort(Clock clock, AppSecurityProperties properties) {
        AppSecurityProperties.RateLimit rateLimit = properties.rateLimit();
        return new InMemoryAuthRateLimiter(
                clock,
                rateLimit.loginMaxAttempts(),
                rateLimit.loginWindow(),
                rateLimit.resetMaxAttempts(),
                rateLimit.resetWindow());
    }

    @Bean
    public TokenService tokenService(
            RefreshSessionRepositoryPort refreshSessionRepository,
            JwtTokenIssuerPort jwtTokenIssuer,
            Clock clock,
            AppSecurityProperties properties) {
        return new TokenService(
                refreshSessionRepository,
                jwtTokenIssuer,
                clock,
                properties.jwt().accessTtl(),
                properties.jwt().refreshTtl());
    }

    @Bean
    public AuthenticationService authenticationService(
            UserRepositoryPort userRepository,
            AuthTokenRepositoryPort authTokenRepository,
            RefreshSessionRepositoryPort refreshSessionRepository,
            EmailOutboxRepositoryPort emailOutboxRepository,
            PasswordHasherPort passwordHasher,
            OutboxPayloadCryptoPort payloadCrypto,
            TokenService tokenService,
            AuthRateLimiterPort rateLimiter,
            Clock clock,
            AppSecurityProperties properties,
            @Value("${app.base-url}") String appBaseUrl) {
        return new AuthenticationService(
                userRepository,
                authTokenRepository,
                refreshSessionRepository,
                emailOutboxRepository,
                passwordHasher,
                payloadCrypto,
                tokenService,
                rateLimiter,
                clock,
                properties.tokens().emailVerificationTtl(),
                properties.tokens().passwordResetTtl(),
                appBaseUrl);
    }
}
