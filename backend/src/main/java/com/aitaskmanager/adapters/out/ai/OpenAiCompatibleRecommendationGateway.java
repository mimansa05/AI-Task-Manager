package com.aitaskmanager.adapters.out.ai;

import com.aitaskmanager.application.recommendation.AiRecommendationGateway;
import com.aitaskmanager.bootstrap.observability.OperationalMetrics;
import com.aitaskmanager.domain.common.DomainException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * OpenAI-compatible HTTP adapter sending only disclosed task fields and zero user/account identifiers.
 */
@Component
public class OpenAiCompatibleRecommendationGateway implements AiRecommendationGateway {

    private static final Logger LOG = LoggerFactory.getLogger(OpenAiCompatibleRecommendationGateway.class);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final boolean enabled;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Duration timeout;
    private final OperationalMetrics metrics;

    public OpenAiCompatibleRecommendationGateway(
            ObjectMapper objectMapper,
            boolean enabled,
            String baseUrl,
            String apiKey,
            String model,
            Duration timeout) {
        this(objectMapper, enabled, baseUrl, apiKey, model, timeout, null);
    }

    @Autowired
    public OpenAiCompatibleRecommendationGateway(
            ObjectMapper objectMapper,
            @Value("${app.ai.enabled:false}") boolean enabled,
            @Value("${app.ai.base-url:}") String baseUrl,
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.model:gpt-4o-mini}") String model,
            @Value("${app.ai.timeout:PT10S}") Duration timeout,
            ObjectProvider<OperationalMetrics> metricsProvider) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey;
        this.model = model;
        this.timeout = timeout;
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.metrics = metricsProvider == null ? null : metricsProvider.getIfAvailable();
    }

    @Override
    public List<SuggestedTask> recommend(List<TaskCandidate> candidates) {
        if (!enabled || baseUrl.isBlank() || apiKey.isBlank()) {
            throw DomainException.dependencyUnavailable(
                    "AI_PROVIDER_UNAVAILABLE",
                    "AI recommendations are currently unavailable. Your tasks remain fully accessible.");
        }
        try {
            String requestBody = buildRequestBody(candidates);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/v1/chat/completions"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.warn("AI provider returned non-success status={}", response.statusCode());
                if (metrics != null) {
                    metrics.recordAiDependencyError("AI_HTTP_" + response.statusCode());
                }
                throw DomainException.dependencyUnavailable(
                        "AI_PROVIDER_UNAVAILABLE",
                        "AI recommendations could not be loaded right now.");
            }
            return parseSuggestions(response.body());
        } catch (DomainException ex) {
            if (metrics != null) {
                metrics.recordAiDependencyError(ex.getCode());
            }
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            if (metrics != null) {
                metrics.recordAiDependencyError("AI_INTERRUPTED");
            }
            throw DomainException.dependencyUnavailable(
                    "AI_PROVIDER_UNAVAILABLE",
                    "AI recommendations could not be loaded right now.");
        } catch (IOException | RuntimeException ex) {
            LOG.warn("AI provider request failed type={}", ex.getClass().getSimpleName());
            if (metrics != null) {
                metrics.recordAiDependencyError("AI_TRANSPORT_ERROR");
            }
            throw DomainException.dependencyUnavailable(
                    "AI_PROVIDER_UNAVAILABLE",
                    "AI recommendations could not be loaded right now.");
        }
    }

    private String buildRequestBody(List<TaskCandidate> candidates) {
        List<Map<String, Object>> sanitizedTasks = new ArrayList<>(candidates.size());
        for (TaskCandidate candidate : candidates) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("taskId", candidate.taskId().toString());
            item.put("title", candidate.title());
            if (candidate.details() != null) {
                item.put("details", candidate.details());
            }
            item.put("priority", candidate.priority().name());
            item.put("status", candidate.status().name());
            if (candidate.dueAt() != null) {
                item.put("dueAt", candidate.dueAt().toString());
            }
            item.put("overdue", candidate.overdue());
            sanitizedTasks.add(item);
        }

        String userPrompt = "Rank these incomplete tasks to work on next. "
                + "Respond strictly as JSON object {\"recommendations\":[{\"taskId\":\"...\",\"reason\":\"...\"}]}. "
                + "Tasks: " + objectMapper.writeValueAsString(sanitizedTasks);

        Map<String, Object> payload = Map.of(
                "model", model,
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content",
                                "You prioritize tasks from the supplied JSON list only and explain briefly."),
                        Map.of("role", "user", "content", userPrompt)));
        return objectMapper.writeValueAsString(payload);
    }

    private List<SuggestedTask> parseSuggestions(String rawResponse) {
        JsonNode root = objectMapper.readTree(rawResponse);
        JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
        if (!contentNode.isString()) {
            throw DomainException.dependencyUnavailable(
                    "AI_PROVIDER_MALFORMED",
                    "AI recommendations could not be loaded right now.");
        }
        JsonNode parsed = objectMapper.readTree(contentNode.asString());
        JsonNode recommendations = parsed.path("recommendations");
        if (!recommendations.isArray()) {
            throw DomainException.dependencyUnavailable(
                    "AI_PROVIDER_MALFORMED",
                    "AI recommendations could not be loaded right now.");
        }
        List<SuggestedTask> results = new ArrayList<>();
        int rank = 1;
        for (JsonNode node : recommendations) {
            String rawId = node.path("taskId").asString(null);
            if (rawId == null) {
                continue;
            }
            try {
                UUID taskId = UUID.fromString(rawId);
                String reason = node.path("reason").asString("");
                results.add(new SuggestedTask(taskId, rank++, reason));
            } catch (IllegalArgumentException ignored) {
                // Reject invalid UUIDs returned by model
            }
        }
        return results;
    }
}
