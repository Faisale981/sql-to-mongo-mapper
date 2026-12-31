package com.acme.mapper.reason;

import com.acme.mapper.config.MapperProperties;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * {@link LlmClient} that calls the Anthropic Messages API ({@code POST /v1/messages}).
 *
 * <p>Transient failures (HTTP 429 and 5xx) are retried with exponential backoff. Check the current
 * Anthropic API documentation for model names and request fields before going live.
 */
@Component
public class AnthropicLlmClient implements LlmClient {

    private static final int MAX_ATTEMPTS = 3;

    private final RestClient http;
    private final MapperProperties.Llm settings;

    /**
     * Creates the client.
     *
     * @param builder    Spring's {@link RestClient} builder
     * @param properties application settings
     */
    public AnthropicLlmClient(RestClient.Builder builder, MapperProperties properties) {
        this.settings = properties.llm();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(settings.timeoutSeconds() * 1000);
        this.http = builder.baseUrl(settings.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public String complete(String system, String user) {
        String key = settings.apiKey();
        if (key == null || key.isBlank()) {
            throw new LlmException("mapper.llm.api-key (ANTHROPIC_API_KEY) is not configured");
        }
        Map<String, Object> body = Map.of(
                "model", settings.model(),
                "max_tokens", settings.maxTokens(),
                "system", system,
                "messages", List.of(Map.of("role", "user", "content", user)));

        for (int attempt = 1; ; attempt++) {
            try {
                JsonNode response = http.post().uri("/v1/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("x-api-key", key)
                        .header("anthropic-version", "2023-06-01")
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);
                return textOf(response);
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                boolean transientError = status == 429 || status >= 500;
                if (!transientError || attempt >= MAX_ATTEMPTS) {
                    throw new LlmException("LLM call failed with HTTP " + status + ": "
                            + truncate(e.getResponseBodyAsString()), e);
                }
                sleep(1000L * (1L << attempt));
            }
        }
    }

    private static String textOf(JsonNode response) {
        if (response == null) {
            throw new LlmException("Empty response from the LLM");
        }
        if ("max_tokens".equals(response.path("stop_reason").asText())) {
            throw new LlmException("The LLM answer was truncated; raise mapper.llm.max-tokens or analyse fewer tables");
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode block : response.path("content")) {
            if ("text".equals(block.path("type").asText())) {
                text.append(block.path("text").asText());
            }
        }
        if (text.isEmpty()) {
            throw new LlmException("The LLM response contained no text");
        }
        return text.toString();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted while waiting to retry the LLM call", e);
        }
    }

    private static String truncate(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}
