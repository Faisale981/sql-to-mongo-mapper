package com.acme.mapper;

import com.acme.mapper.config.MapperProperties;
import com.acme.mapper.introspect.ColumnMeta;
import com.acme.mapper.introspect.ForeignKeyMeta;
import com.acme.mapper.introspect.TableMeta;
import com.acme.mapper.plan.Cardinality;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.FieldMap;
import com.acme.mapper.plan.IndexKey;
import com.acme.mapper.plan.IndexPlan;
import com.acme.mapper.plan.Join;
import com.acme.mapper.plan.MappingPlan;
import com.acme.mapper.plan.SnapshotPlan;
import com.acme.mapper.profile.RelationshipProfile;
import com.acme.mapper.reason.EmbeddingPattern;
import com.acme.mapper.reason.SchemaContext;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Shared test data: the customers / products / orders / order_items schema used throughout the docs. */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static MapperProperties props() {
        return new MapperProperties("public",
                new MapperProperties.Llm("http://localhost", "key", "model", 1000, 30),
                new MapperProperties.Migrate(100),
                new MapperProperties.Limits(100, 1_048_576));
    }

    private static ColumnMeta col(String name, int type, boolean nullable) {
        return new ColumnMeta(name, "T", type, 50, nullable);
    }

    private static ForeignKeyMeta fk(String name, String child, String childCol, String parent) {
        return new ForeignKeyMeta(name, child, List.of(childCol), parent, List.of("id"), false);
    }

    public static SchemaContext context() {
        TableMeta customers = new TableMeta("customers", List.of(col("id", Types.BIGINT, false),
                col("name", Types.VARCHAR, false), col("email", Types.VARCHAR, true)),
                List.of("id"), List.of(), List.of(), 200);
        TableMeta products = new TableMeta("products", List.of(col("id", Types.BIGINT, false),
                col("sku", Types.VARCHAR, false), col("name", Types.VARCHAR, false)),
                List.of("id"), List.of(), List.of(), 50);
        TableMeta orders = new TableMeta("orders", List.of(col("id", Types.BIGINT, false),
                col("customer_id", Types.BIGINT, false), col("status", Types.VARCHAR, false),
                col("placed_at", Types.TIMESTAMP, false)),
                List.of("id"), List.of(fk("fk_orders_customer", "orders", "customer_id", "customers")), List.of(), 2000);
        TableMeta items = new TableMeta("order_items", List.of(col("order_id", Types.BIGINT, false),
                col("product_id", Types.BIGINT, false), col("qty", Types.INTEGER, false),
                col("unit_price", Types.DECIMAL, false)),
                List.of("order_id", "product_id"),
                List.of(fk("fk_items_order", "order_items", "order_id", "orders"),
                        fk("fk_items_product", "order_items", "product_id", "products")), List.of(), 6000);

        List<RelationshipProfile> relationships = List.of(
                new RelationshipProfile("customers", "orders", "customer_id", 200, 2000, 10, 14, false),
                new RelationshipProfile("orders", "order_items", "order_id", 2000, 6000, 3, 3, false),
                new RelationshipProfile("products", "order_items", "product_id", 50, 6000, 120, 120, false));
        return new SchemaContext("public", null, List.of(customers, products, orders, items), relationships,
                Map.of("orders.customer_id -> customers", EmbeddingPattern.AI_DECIDES),
                Map.of("customers", 100.0, "products", 100.0, "orders", 100.0, "order_items", 80.0),
                props().limits());
    }

    public static List<FieldMap> rootFields() {
        return List.of(new FieldMap("status", "status", "string", true),
                new FieldMap("placed_at", "placedAt", "date", true));
    }

    public static SnapshotPlan customerSnapshot(Join via) {
        return new SnapshotPlan("customer", "customers", via,
                List.of(new FieldMap("id", "id", "long", true), new FieldMap("name", "name", "string", true)));
    }

    public static Join customerJoin() {
        return new Join("orders", "customer_id", "customers", "id");
    }

    public static EmbedPlan itemsEmbed() {
        return new EmbedPlan("items", "order_items", Cardinality.MANY,
                new Join("order_items", "order_id", "orders", "id"),
                List.of(new FieldMap("qty", "qty", "int", true), new FieldMap("unit_price", "price", "decimal", true)),
                List.of(new SnapshotPlan("product", "products", new Join("order_items", "product_id", "products", "id"),
                        List.of(new FieldMap("sku", "sku", "string", true), new FieldMap("name", "name", "string", true)))));
    }

    public static List<IndexPlan> defaultIndexes() {
        return List.of(new IndexPlan(List.of(new IndexKey("customer.id", 1), new IndexKey("placedAt", -1)), false));
    }

    public static CollectionPlan ordersCollection(List<FieldMap> fields, List<SnapshotPlan> snapshots,
                                                  List<IndexPlan> indexes) {
        return new CollectionPlan("orders", "orders", List.of("id"), fields, snapshots, List.of(itemsEmbed()),
                indexes, "Order screen reads customer and lines together.");
    }

    public static CollectionPlan validOrders() {
        return ordersCollection(rootFields(), List.of(customerSnapshot(customerJoin())), defaultIndexes());
    }

    public static MappingPlan validPlan() {
        return new MappingPlan(List.of(validOrders()), List.of());
    }

    /** Builds a case-insensitive row map like the one produced by JdbcRows. */
    public static Map<String, Object> row(Object... keyValues) {
        Map<String, Object> row = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put((String) keyValues[i], keyValues[i + 1]);
        }
        return row;
    }
}
