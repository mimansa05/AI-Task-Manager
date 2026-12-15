package com.aitaskmanager.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.adapters.out.email.OutboxEmailCapture;
import com.aitaskmanager.support.IntegrationTestBase;
import java.util.List;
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
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

class AuthenticationApiTest extends IntegrationTestBase {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @LocalServerPort
    private int port;

    @Autowired
    private OutboxEmailCapture emailCapture;

    private RestTemplate rest;

    @BeforeEach
    void setUp() {
        emailCapture.clear();
        rest = new RestTemplate();
        rest.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public boolean hasError(org.springframework.http.client.ClientHttpResponse response) {
                return false;
            }
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void fullAccountLifecycleAndNonEnumeratingReset() {
        String email = "auth-it-" + System.nanoTime() + "@example.com";

        ResponseEntity<Map> regResp = post("/api/v1/auth/register", Map.of(
                "email", email,
                "password", "correct-horse-battery",
                "timeZone", "UTC"));
        assertThat(regResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);

        ResponseEntity<Map> unverifiedLogin = post("/api/v1/auth/login", Map.of(
                "email", email,
                "password", "correct-horse-battery"));
        assertThat(unverifiedLogin.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String verifyToken = extractLastToken();
        ResponseEntity<Map> verifyResp = post("/api/v1/auth/verify-email", Map.of("token", verifyToken));
        assertThat(verifyResp.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> reuseVerify = post("/api/v1/auth/verify-email", Map.of("token", verifyToken));
        assertThat(reuseVerify.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<Map> loginResp = post("/api/v1/auth/login", Map.of(
                "email", email,
                "password", "correct-horse-battery"));
        assertThat(loginResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        String accessToken = (String) loginResp.getBody().get("accessToken");
        String refreshCookie = extractCookie(loginResp.getHeaders());
        assertThat(accessToken).isNotBlank();
        assertThat(refreshCookie).contains("ai_tm_refresh=");

        HttpHeaders authHeaders = new HttpHeaders();
        authHeaders.setBearerAuth(accessToken);
        ResponseEntity<Map> meResp = rest.exchange(
                url("/api/v1/users/me"),
                HttpMethod.GET,
                new HttpEntity<>(authHeaders),
                Map.class);
        assertThat(meResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(meResp.getBody().get("email")).isEqualTo(email);

        HttpHeaders refreshHeaders = new HttpHeaders();
        refreshHeaders.add(HttpHeaders.COOKIE, refreshCookie);
        ResponseEntity<Map> refreshResp = rest.exchange(
                url("/api/v1/auth/refresh"),
                HttpMethod.POST,
                new HttpEntity<>(refreshHeaders),
                Map.class);
        assertThat(refreshResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        String rotatedCookie = extractCookie(refreshResp.getHeaders());

        ResponseEntity<Map> resetUnknown = post("/api/v1/auth/password-reset/request",
                Map.of("email", "unknown-" + System.nanoTime() + "@example.com"));
        ResponseEntity<Map> resetKnown = post("/api/v1/auth/password-reset/request",
                Map.of("email", email));
        assertThat(resetUnknown.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(resetKnown.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(resetKnown.getBody().get("message")).isEqualTo(resetUnknown.getBody().get("message"));

        String resetToken = extractLastToken();
        ResponseEntity<Map> resetConfirm = post("/api/v1/auth/password-reset/confirm", Map.of(
                "token", resetToken,
                "newPassword", "brand-new-secure-passphrase"));
        assertThat(resetConfirm.getStatusCode()).isEqualTo(HttpStatus.OK);

        HttpHeaders revokedRefreshHeaders = new HttpHeaders();
        revokedRefreshHeaders.add(HttpHeaders.COOKIE, rotatedCookie);
        ResponseEntity<Map> postResetRefresh = rest.exchange(
                url("/api/v1/auth/refresh"),
                HttpMethod.POST,
                new HttpEntity<>(revokedRefreshHeaders),
                Map.class);
        assertThat(postResetRefresh.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<Map> newLogin = post("/api/v1/auth/login", Map.of(
                "email", email,
                "password", "brand-new-secure-passphrase"));
        assertThat(newLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    @SuppressWarnings("rawtypes")
    private ResponseEntity<Map> post(String path, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity(url(path), new HttpEntity<>(body, headers), Map.class);
    }

    private String extractLastToken() {
        String latest = emailCapture.lastBody();
        Matcher matcher = TOKEN_PATTERN.matcher(latest);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String extractCookie(HttpHeaders headers) {
        List<String> setCookies = headers.get(HttpHeaders.SET_COOKIE);
        assertThat(setCookies).isNotNull().isNotEmpty();
        return setCookies.getFirst().split(";", 2)[0];
    }
}
