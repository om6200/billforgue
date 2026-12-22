package com.omp.billforgue.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.omp.billforgue.Common.AiNotConfiguredException;
import com.omp.billforgue.Common.AiUnavailableException;

@Component
public class AiClient {

    private final RestClient client;
    private final String apiKey;
    private final String model;

    public AiClient(
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.model:gemini-2.5-flash}") String model) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.client = RestClient.builder()
                .requestFactory(factory)
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .build();
        this.apiKey = apiKey;
        this.model = model;
    }

    public String complete(String system, String user) {
        if (apiKey.isBlank()) {
            throw new AiNotConfiguredException();
        }

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", system))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", user)))),
                "generationConfig", Map.of("maxOutputTokens", 600, "temperature", 0.2));

        try {
            Object response = client.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Object.class);
            return extractText(response);
        } catch (RuntimeException exception) {
            throw new AiUnavailableException(exception);
        }
    }

    private String extractText(Object response) {
        if (response instanceof Map<?, ?> result
                && result.get("candidates") instanceof List<?> candidates
                && !candidates.isEmpty()
                && candidates.get(0) instanceof Map<?, ?> candidate
                && candidate.get("content") instanceof Map<?, ?> content
                && content.get("parts") instanceof List<?> parts
                && !parts.isEmpty()
                && parts.get(0) instanceof Map<?, ?> part
                && part.get("text") instanceof String text
                && !text.isBlank()) {
            return text.trim();
        }
        throw new IllegalStateException("Empty AI reply");
    }
}
