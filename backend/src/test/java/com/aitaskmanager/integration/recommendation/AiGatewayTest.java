package com.aitaskmanager.integration.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aitaskmanager.adapters.out.ai.OpenAiCompatibleRecommendationGateway;
import com.aitaskmanager.application.recommendation.AiRecommendationGateway;
import com.aitaskmanager.domain.common.DomainException;
import com.aitaskmanager.domain.common.ErrorCategory;
import com.aitaskmanager.domain.task.TaskPriority;
import com.aitaskmanager.domain.task.TaskStatus;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class AiGatewayTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void parsesValidSuggestionsAndNeverIncludesUserIdentifiersInRequest() throws IOException {
        UUID taskId = UUID.randomUUID();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String responseJson = """
                    {
                      "choices": [
                        {
                          "message": {
                            "content": "{\\"recommendations\\":[{\\"taskId\\":\\"%s\\",\\"reason\\":\\"Due soon\\"}]}"
                          }
                        }
                      ]
                    }
                    """.formatted(taskId);
            byte[] bytes = responseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();

        String baseUrl = "http://localhost:" + server.getAddress().getPort();
        OpenAiCompatibleRecommendationGateway gateway = new OpenAiCompatibleRecommendationGateway(
                new ObjectMapper(), true, baseUrl, "test-key", "gpt-4o-mini", Duration.ofSeconds(3));

        List<AiRecommendationGateway.SuggestedTask> results = gateway.recommend(List.of(
                new AiRecommendationGateway.TaskCandidate(
                        taskId, "Submit taxes", "2026 filing", TaskPriority.HIGH, TaskStatus.TO_DO, null, false)));

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().taskId()).isEqualTo(taskId);
        assertThat(results.getFirst().reason()).isEqualTo("Due soon");
        assertThat(capturedBody.get()).doesNotContain("email", "ownerId", "userId");
    }

    @Test
    void mapsMalformedOrFailingProviderToDependencyUnavailable() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] bytes = "{\"choices\":[{\"message\":{\"content\":\"not-json\"}}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();

        String baseUrl = "http://localhost:" + server.getAddress().getPort();
        OpenAiCompatibleRecommendationGateway gateway = new OpenAiCompatibleRecommendationGateway(
                new ObjectMapper(), true, baseUrl, "test-key", "gpt-4o-mini", Duration.ofSeconds(3));

        assertThatThrownBy(() -> gateway.recommend(List.of(
                new AiRecommendationGateway.TaskCandidate(
                        UUID.randomUUID(), "Task", null, TaskPriority.LOW, TaskStatus.TO_DO, null, false))))
                .isInstanceOf(DomainException.class)
                .extracting("category")
                .isEqualTo(ErrorCategory.DEPENDENCY_UNAVAILABLE);
    }
}
