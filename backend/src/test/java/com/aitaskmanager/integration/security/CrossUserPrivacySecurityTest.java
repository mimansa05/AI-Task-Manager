package com.aitaskmanager.integration.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.adapters.out.email.OutboxEmailCapture;
import com.aitaskmanager.support.IntegrationTestBase;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

/**
 * Cross-story ownership, authorization, and AI consent gate integration tests (FR-012, NFR-004, SC-004).
 */
class CrossUserPrivacySecurityTest extends IntegrationTestBase {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @LocalServerPort
    private int port;

    @Autowired
    private OutboxEmailCapture emailCapture;

    private RestTemplate rest;

    @BeforeEach
    void setUp() {
        emailCapture.clear();
        rest = new RestTemplate(new JdkClientHttpRequestFactory());
        rest.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public boolean hasError(org.springframework.http.client.ClientHttpResponse response) {
                return false;
            }
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void enforcesCrossUserIsolationAcrossTasksCategoriesRecommendationsAndAnalytics() {
        String tokenA = registerVerifyAndLogin("sec-a-" + System.nanoTime() + "@example.com");
        String tokenB = registerVerifyAndLogin("sec-b-" + System.nanoTime() + "@example.com");

        HttpHeaders headersA = bearer(tokenA);
        HttpHeaders headersB = bearer(tokenB);

        ResponseEntity<Map> catA = rest.exchange(
                url("/api/v1/categories"),
                HttpMethod.POST,
                new HttpEntity<>(Map.of("name", "Private A"), headersA),
                Map.class);
        assertThat(catA.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String catIdA = (String) catA.getBody().get("id");

        ResponseEntity<Map> taskA = rest.exchange(
                url("/api/v1/tasks"),
                HttpMethod.POST,
                new HttpEntity<>(Map.of("title", "Secret A", "categoryId", catIdA), headersA),
                Map.class);
        assertThat(taskA.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String taskIdA = (String) taskA.getBody().get("id");

        // User B cannot view, update, move, or delete User A's task or use User A's category
        assertThat(rest.exchange(url("/api/v1/tasks/" + taskIdA), HttpMethod.GET,
                new HttpEntity<>(headersB), Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rest.exchange(url("/api/v1/tasks/" + taskIdA), HttpMethod.PATCH,
                new HttpEntity<>(Map.of("version", 0, "title", "Hijack"), headersB), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rest.exchange(url("/api/v1/tasks/" + taskIdA), HttpMethod.DELETE,
                new HttpEntity<>(headersB), Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rest.exchange(url("/api/v1/tasks"), HttpMethod.POST,
                new HttpEntity<>(Map.of("title", "Cross cat", "categoryId", catIdA), headersB), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // AI recommendations blocked without explicit consent
        assertThat(rest.exchange(url("/api/v1/ai/recommendations/generate"), HttpMethod.POST,
                new HttpEntity<>(headersA), Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // User B analytics cannot include User A's created task
        ResponseEntity<Map> analyticsB = rest.exchange(
                url("/api/v1/analytics/summary"),
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                Map.class);
        assertThat(analyticsB.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) analyticsB.getBody().get("tasksCreated")).intValue()).isZero();
    }

    @SuppressWarnings("unchecked")
    private String registerVerifyAndLogin(String email) {
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        rest.postForEntity(url("/api/v1/auth/register"),
                new HttpEntity<>(Map.of("email", email, "password", "correct-horse-battery", "timeZone", "UTC"), json),
                Map.class);

        Matcher matcher = TOKEN_PATTERN.matcher(emailCapture.lastBody());
        assertThat(matcher.find()).isTrue();
        rest.postForEntity(url("/api/v1/auth/verify-email"),
                new HttpEntity<>(Map.of("token", matcher.group(1)), json), Map.class);

        ResponseEntity<Map> login = rest.postForEntity(url("/api/v1/auth/login"),
                new HttpEntity<>(Map.of("email", email, "password", "correct-horse-battery"), json), Map.class);
        return (String) login.getBody().get("accessToken");
    }

    private HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
