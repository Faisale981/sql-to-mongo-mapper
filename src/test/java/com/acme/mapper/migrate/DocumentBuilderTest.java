package com.acme.mapper.migrate;

import static com.acme.mapper.TestFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;

import com.acme.mapper.TestFixtures;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;

class DocumentBuilderTest {

    private final DocumentBuilder builder = new DocumentBuilder(new TypeConverter());

    @Test
    void assemblesTheOrderDocumentFromRelatedRows() {
        Map<String, Object> root = row("id", 9001L, "customer_id", 17L, "status", "shipped",
                "placed_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 30, 9, 15)));
        Map<String, Object> line = row("order_id", 9001L, "product_id", 5, "qty", 2, "unit_price", new BigDecimal("45.00"));

        LoadedBatch loaded = new LoadedBatch(
                Map.of("items", Map.of("9001", List.of(line))),
                Map.of("customer", Map.of("17", row("id", 17L, "name", "A. Khan")),
                       "items.product", Map.of("5", row("id", 5L, "sku", "K-204", "name", "Keyboard"))));

        Document doc = builder.build(TestFixtures.validOrders(), root, loaded);

        assertThat(doc.get("_id")).isEqualTo(9001L);
        assertThat(doc.getString("status")).isEqualTo("shipped");
        assertThat(((Document) doc.get("customer")).getString("name")).isEqualTo("A. Khan");
        List<?> items = (List<?>) doc.get("items");
        assertThat(items).hasSize(1);
        Document item = (Document) items.get(0);
        assertThat(item.get("price")).isEqualTo(new Decimal128(new BigDecimal("45.00")));
        assertThat(((Document) item.get("product")).getString("sku")).isEqualTo("K-204");
    }

    @Test
    void ordersWithoutLinesGetAnEmptyArrayAndNullsAreOmitted() {
        Map<String, Object> root = row("id", 1L, "customer_id", null, "status", null, "placed_at", null);
        LoadedBatch empty = new LoadedBatch(Map.of(), Map.of());

        Document doc = builder.build(TestFixtures.validOrders(), root, empty);

        assertThat(doc.get("items")).isEqualTo(List.of());
        assertThat(doc).doesNotContainKeys("status", "customer", "placedAt");
    }

    @Test
    void keyNormalizerMatchesDifferentNumericTypes() {
        assertThat(KeyNormalizer.norm(5)).isEqualTo(KeyNormalizer.norm(5L)).isEqualTo(KeyNormalizer.norm(new BigDecimal("5.00")));
    }
}
