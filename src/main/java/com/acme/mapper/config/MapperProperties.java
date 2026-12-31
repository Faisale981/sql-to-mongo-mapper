package com.acme.mapper.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Typed configuration bound from the {@code mapper.*} properties.
 *
 * @param schema  SQL schema to analyse and migrate
 * @param llm     settings for the LLM that proposes mapping plans
 * @param migrate settings for the data migration
 * @param limits  hard limits applied when validating plans
 */
@ConfigurationProperties(prefix = "mapper")
public record MapperProperties(
        @DefaultValue("public") String schema,
        @DefaultValue Llm llm,
        @DefaultValue Migrate migrate,
        @DefaultValue Limits limits) {

    /**
     * LLM connection settings.
     *
     * @param baseUrl        base URL of the Messages API
     * @param apiKey         API key; keep it in an environment variable or a secret store
     * @param model          model identifier
     * @param maxTokens      maximum tokens for a plan response
     * @param timeoutSeconds read timeout for one call
     */
    public record Llm(
            @DefaultValue("https://api.anthropic.com") String baseUrl,
            String apiKey,
            @DefaultValue("claude-sonnet-5-5") String model,
            @DefaultValue("8000") int maxTokens,
            @DefaultValue("120") int timeoutSeconds) {
    }

    /**
     * Migration settings.
     *
     * @param batchSize number of root rows loaded and written per batch
     */
    public record Migrate(@DefaultValue("2000") int batchSize) {
    }

    /**
     * Safety limits used by the rules engine and the plan validator.
     *
     * @param maxEmbeddedArray largest measured fan-out that may be embedded as an array
     * @param maxDocBytes      estimated document size budget in bytes
     */
    public record Limits(
            @DefaultValue("100") long maxEmbeddedArray,
            @DefaultValue("1048576") long maxDocBytes) {
    }
}
