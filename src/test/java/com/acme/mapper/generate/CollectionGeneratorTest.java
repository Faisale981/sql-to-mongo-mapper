package com.acme.mapper.generate;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.mapper.TestFixtures;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class CollectionGeneratorTest {

    private final CollectionGenerator generator = new CollectionGenerator(null);

    @Test
    void buildsAStrictSchemaFromThePlan() {
        Document schema = generator.rootSchema(TestFixtures.validOrders());
        Document properties = (Document) schema.get("properties");

        assertThat(schema.getString("bsonType")).isEqualTo("object");
        assertThat(schema.getList("required", String.class)).contains("status", "placedAt", "items");

        Document items = (Document) properties.get("items");
        assertThat(items.getString("bsonType")).isEqualTo("array");
        Document price = (Document) ((Document) ((Document) items.get("items")).get("properties")).get("price");
        assertThat(price.getString("bsonType")).isEqualTo("decimal");

        Document customer = (Document) properties.get("customer");
        assertThat(customer.get("bsonType")).isEqualTo(List.of("object", "null"));
    }

    @Test
    void neverEmitsAnEmptyRequiredArray() {
        Document schema = generator.rootSchema(new com.acme.mapper.plan.CollectionPlan("x", "x", List.of("id"),
                List.of(), List.of(), List.of(), List.of(), ""));
        assertThat(schema).doesNotContainKey("required");
    }
}
