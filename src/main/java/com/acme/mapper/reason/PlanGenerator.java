package com.acme.mapper.reason;

import com.acme.mapper.plan.MappingPlan;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Asks the LLM for a {@link MappingPlan}, parses and validates the answer, and retries once with
 * the validation errors fed back to the model.
 *
 * <p>For large schemas, split the tables into clusters (connected components of the foreign key
 * graph) and call this class once per cluster instead of sending hundreds of tables at once.
 */
@Service
public class PlanGenerator {

    private static final Logger log = LoggerFactory.getLogger(PlanGenerator.class);
    private static final int MAX_ATTEMPTS = 2;

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final LlmClient llm;
    private final PlanValidator validator;

    /**
     * Creates the generator.
     *
     * @param llm       the language model client
     * @param validator the deterministic validator
     */
    public PlanGenerator(LlmClient llm, PlanValidator validator) {
        this.llm = llm;
        this.validator = validator;
    }

    /**
     * Generates a valid plan for the given schema.
     *
     * @param ctx schema structure, statistics and hints
     * @return a normalised plan that passed validation
     * @throws PlanRejectedException if no valid plan was obtained after the retry
     * @throws LlmException          if the model call fails
     */
    public MappingPlan generate(SchemaContext ctx) {
        String user = toJson(ctx);
        String prompt = user;
        List<String> errors = List.of();
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String raw = llm.complete(Prompts.SYSTEM, prompt);
            try {
                MappingPlan parsed = MAPPER.readValue(JsonText.extractObject(raw), MappingPlan.class);
                MappingPlan plan = PlanNormalizer.fillTypes(parsed, ctx);
                errors = validator.validate(plan, ctx);
                if (errors.isEmpty()) {
                    return plan;
                }
            } catch (JsonProcessingException | IllegalArgumentException e) {
                errors = List.of("The answer was not a valid JSON mapping plan: " + e.getMessage());
            }
            log.warn("Plan attempt {} rejected with {} error(s)", attempt, errors.size());
            prompt = user + "\n\nYour previous answer was rejected for these reasons:\n- "
                    + String.join("\n- ", errors) + "\nReturn the corrected, complete JSON object only.";
        }
        throw new PlanRejectedException(errors);
    }

    private static String toJson(SchemaContext ctx) {
        try {
            return MAPPER.writeValueAsString(ctx);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise the schema context", e);
        }
    }
}
