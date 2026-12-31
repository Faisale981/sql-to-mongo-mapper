package com.acme.mapper.reason;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.acme.mapper.TestFixtures;
import com.acme.mapper.plan.MappingPlan;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PlanGeneratorTest {

    private final SchemaContext ctx = TestFixtures.context();

    private PlanGenerator generatorAnswering(AtomicInteger calls, String... answers) {
        Deque<String> queue = new ArrayDeque<>(List.of(answers));
        LlmClient fake = (system, user) -> {
            calls.incrementAndGet();
            return queue.poll();
        };
        return new PlanGenerator(fake, new PlanValidator());
    }

    @Test
    void retriesOnceWhenTheFirstAnswerIsNotJson() throws Exception {
        String valid = new ObjectMapper().writeValueAsString(TestFixtures.validPlan());
        AtomicInteger calls = new AtomicInteger();
        MappingPlan plan = generatorAnswering(calls, "Sorry, here you go: nothing", "```json\n" + valid + "\n```")
                .generate(ctx);
        assertThat(calls).hasValue(2);
        assertThat(plan.collections()).hasSize(1);
        assertThat(plan.collections().get(0).name()).isEqualTo("orders");
    }

    @Test
    void givesUpAfterTwoInvalidAnswers() {
        AtomicInteger calls = new AtomicInteger();
        PlanGenerator generator = generatorAnswering(calls, "{}", "{}");
        assertThatThrownBy(() -> generator.generate(ctx)).isInstanceOf(PlanRejectedException.class);
        assertThat(calls).hasValue(2);
    }

    @Test
    void extractsJsonFromSurroundingText() {
        assertThat(JsonText.extractObject("Here: {\"a\":1} done")).isEqualTo("{\"a\":1}");
    }
}
