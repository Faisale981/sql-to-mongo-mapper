package com.acme.mapper.reason;

import com.acme.mapper.config.MapperProperties;
import com.acme.mapper.profile.RelationshipProfile;
import java.util.OptionalDouble;
import org.springframework.stereotype.Component;

/**
 * Cheap, deterministic first pass over each relationship. It settles obvious cases consistently and
 * leaves the rest to the AI, which keeps LLM cost and variance down.
 */
@Component
public class RuleEngine {

    /** Fan-out above this multiple of the array limit is never embedded. */
    private static final long UNBOUNDED_FACTOR = 10;
    private static final double READ_TOGETHER_THRESHOLD = 0.7;

    private final MapperProperties properties;

    /**
     * Creates the engine.
     *
     * @param properties application settings (provides the fan-out limit)
     */
    public RuleEngine(MapperProperties properties) {
        this.properties = properties;
    }

    /**
     * Suggests a pattern for one relationship.
     *
     * @param profile      measured statistics
     * @param readTogether share of queries reading parent and child together, if known
     * @return the suggested pattern
     */
    public EmbeddingPattern suggest(RelationshipProfile profile, OptionalDouble readTogether) {
        long limit = properties.limits().maxEmbeddedArray();
        if (profile.maxFanout() <= 1) {
            return EmbeddingPattern.EMBED_ONE;
        }
        if (profile.maxFanout() > limit * UNBOUNDED_FACTOR) {
            return EmbeddingPattern.REFERENCE;
        }
        if (profile.maxFanout() <= limit && readTogether.isPresent()
                && readTogether.getAsDouble() >= READ_TOGETHER_THRESHOLD) {
            return EmbeddingPattern.EMBED_ARRAY;
        }
        return EmbeddingPattern.AI_DECIDES;
    }
}
