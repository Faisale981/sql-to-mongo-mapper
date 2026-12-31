package com.acme.mapper.reason;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.mapper.TestFixtures;
import com.acme.mapper.profile.RelationshipProfile;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class RuleEngineTest {

    private final RuleEngine engine = new RuleEngine(TestFixtures.props());

    private static RelationshipProfile profile(long maxFanout) {
        return new RelationshipProfile("orders", "order_items", "order_id", 100, 300, 3, maxFanout, false);
    }

    @Test
    void oneChildPerParentIsEmbeddedAsSubDocument() {
        assertThat(engine.suggest(profile(1), OptionalDouble.empty())).isEqualTo(EmbeddingPattern.EMBED_ONE);
    }

    @Test
    void boundedChildrenReadTogetherAreEmbeddedAsArray() {
        assertThat(engine.suggest(profile(40), OptionalDouble.of(0.9))).isEqualTo(EmbeddingPattern.EMBED_ARRAY);
    }

    @Test
    void hugeFanOutIsReferenced() {
        assertThat(engine.suggest(profile(5000), OptionalDouble.of(0.99))).isEqualTo(EmbeddingPattern.REFERENCE);
    }

    @Test
    void unknownWorkloadLeavesDecisionToAi() {
        assertThat(engine.suggest(profile(40), OptionalDouble.empty())).isEqualTo(EmbeddingPattern.AI_DECIDES);
    }
}
