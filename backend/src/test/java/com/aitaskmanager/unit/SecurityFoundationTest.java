package com.aitaskmanager.unit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aitaskmanager.adapters.in.rest.error.RestExceptionHandler;
import com.aitaskmanager.bootstrap.security.AppSecurityProperties;
import com.aitaskmanager.bootstrap.security.CorrelationIdFilter;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.bootstrap.security.JwtConfiguration;
import com.aitaskmanager.bootstrap.security.ProblemDetailWriter;
import com.aitaskmanager.bootstrap.security.SecurityConfiguration;
import com.aitaskmanager.domain.common.DomainException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = SecurityFoundationTest.ProbeController.class)
@Import({
        SecurityConfiguration.class,
        JwtConfiguration.class,
        ProblemDetailWriter.class,
        CorrelationIdFilter.class,
        CurrentUserProvider.class,
        RestExceptionHandler.class,
        SecurityFoundationTest.TestBeans.class
})
@TestPropertySource(properties = {
        "app.security.jwt.secret=test-only-jwt-signing-secret-must-be-at-least-32-bytes",
        "app.security.jwt.issuer=https://ai-task-manager.local",
        "app.security.jwt.audience=ai-task-manager-api",
        "app.security.jwt.access-ttl=PT15M",
        "app.security.jwt.refresh-ttl=P7D",
        "app.security.tokens.email-verification-ttl=PT24H",
        "app.security.tokens.password-reset-ttl=PT1H",
        "app.security.cookie.name=ai_tm_refresh",
        "app.security.cookie.secure=false",
        "app.security.cookie.same-site=Strict",
        "app.security.cookie.path=/api/v1/auth",
        "app.security.allowed-origins[0]=http://localhost:5173"
})
class SecurityFoundationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private AppSecurityProperties properties;

    @Test
    void protectedRouteRejectsMissingBearerTokenWithProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/probe/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void protectedRouteRejectsUnverifiedJwtClaim() throws Exception {
        String token = encodeToken(UUID.randomUUID().toString(), false, properties.jwt().audience());
        mockMvc.perform(get("/api/v1/probe/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRouteRejectsWrongAudience() throws Exception {
        String token = encodeToken(UUID.randomUUID().toString(), true, "wrong-audience");
        mockMvc.perform(get("/api/v1/probe/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRouteAcceptsValidVerifiedJwtAndMapsOwnerId() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = encodeToken(userId.toString(), true, properties.jwt().audience());
        mockMvc.perform(get("/api/v1/probe/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(userId.toString()));
    }

    @Test
    void crossOriginCookieRefreshIsBlocked() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Origin", "https://evil.example"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ORIGIN_FORBIDDEN"));
    }

    @Test
    void unexpectedErrorDoesNotLeakStackTraceOrMessage() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = encodeToken(userId.toString(), true, properties.jwt().audience());
        mockMvc.perform(get("/api/v1/probe/boom")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
    }

    private String encodeToken(String subject, boolean verified, String audience) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwt().issuer())
                .audience(List.of(audience))
                .subject(subject)
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plusSeconds(300))
                .claim("verified", verified)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        ProbeController probeController(CurrentUserProvider currentUserProvider) {
            return new ProbeController(currentUserProvider);
        }
    }

    @RestController
    @RequestMapping("/api/v1/probe")
    static class ProbeController {
        private final CurrentUserProvider currentUserProvider;

        ProbeController(CurrentUserProvider currentUserProvider) {
            this.currentUserProvider = currentUserProvider;
        }

        @GetMapping("/me")
        String me() {
            return currentUserProvider.requireUserId().toString();
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("Sensitive internal database detail");
        }

        @GetMapping("/conflict")
        String conflict() {
            throw DomainException.conflict("TEST_CONFLICT", "Conflict occurred.");
        }
    }
}
