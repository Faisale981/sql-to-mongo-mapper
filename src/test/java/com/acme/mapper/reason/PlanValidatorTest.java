package com.acme.mapper.reason;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.mapper.TestFixtures;
import com.acme.mapper.plan.Cardinality;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.FieldMap;
import com.acme.mapper.plan.IndexKey;
import com.acme.mapper.plan.IndexPlan;
import com.acme.mapper.plan.Join;
import com.acme.mapper.plan.MappingPlan;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlanValidatorTest {

    private final PlanValidator validator = new PlanValidator();
    private final SchemaContext ctx = TestFixtures.context();

    @Test
    void acceptsAWellFormedPlan() {
        assertThat(validator.validate(TestFixtures.validPlan(), ctx)).isEmpty();
    }

    @Test
    void rejectsUnknownColumns() {
        CollectionPlan c = TestFixtures.ordersCollection(
                List.of(new FieldMap("does_not_exist", "x", "string", false)),
                List.of(TestFixtures.customerSnapshot(TestFixtures.customerJoin())), TestFixtures.defaultIndexes());
        assertThat(validator.validate(new MappingPlan(List.of(c), List.of()), ctx))
                .anyMatch(e -> e.contains("unknown column"));
    }

    @Test
    void rejectsJoinsThatAreNotForeignKeys() {
        Join bogus = new Join("orders", "id", "customers", "id");
        CollectionPlan c = TestFixtures.ordersCollection(TestFixtures.rootFields(),
                List.of(TestFixtures.customerSnapshot(bogus)), TestFixtures.defaultIndexes());
        assertThat(validator.validate(new MappingPlan(List.of(c), List.of()), ctx))
                .anyMatch(e -> e.contains("not backed by"));
    }

    @Test
    void rejectsEmbeddedArraysAboveTheFanOutLimit() {
        EmbedPlan tooBig = new EmbedPlan("lines", "order_items", Cardinality.MANY,
                new Join("order_items", "product_id", "products", "id"), List.of(), List.of());
        CollectionPlan c = new CollectionPlan("products", "products", List.of("id"), List.of(),
                List.of(), List.of(tooBig), List.of(), "test");
        assertThat(validator.validate(new MappingPlan(List.of(c), List.of()), ctx))
                .anyMatch(e -> e.contains("fan-out"));
    }

    @Test
    void rejectsIndexesOnMissingFields() {
        IndexPlan bad = new IndexPlan(List.of(new IndexKey("missing.field", 1)), false);
        CollectionPlan c = TestFixtures.ordersCollection(TestFixtures.rootFields(),
                List.of(TestFixtures.customerSnapshot(TestFixtures.customerJoin())), List.of(bad));
        assertThat(validator.validate(new MappingPlan(List.of(c), List.of()), ctx))
                .anyMatch(e -> e.contains("not a field of the planned document"));
    }

    @Test
    void requiresEveryTableToBeMapped() {
        CollectionPlan onlyProducts = new CollectionPlan("products", "products", List.of("id"), List.of(),
                List.of(), List.of(), List.of(), "test");
        assertThat(validator.validate(new MappingPlan(List.of(onlyProducts), List.of()), ctx))
                .contains("Table not mapped: customers", "Table not mapped: orders");
    }

    @Test
    void rejectsEmptyPlans() {
        assertThat(validator.validate(new MappingPlan(List.of(), List.of()), ctx)).isNotEmpty();
    }
}
