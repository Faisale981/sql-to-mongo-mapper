package com.acme.mapper.introspect;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Types;
import java.util.List;
import org.junit.jupiter.api.Test;

class FkInferenceTest {

    private static ColumnMeta col(String name) {
        return new ColumnMeta(name, "BIGINT", Types.BIGINT, 19, false);
    }

    @Test
    void infersUndeclaredKeysFromNamingConvention() {
        TableMeta customers = new TableMeta("customers", List.of(col("id")), List.of("id"), List.of(), List.of(), -1);
        TableMeta orders = new TableMeta("orders", List.of(col("id"), col("customer_id")), List.of("id"),
                List.of(), List.of(), -1);

        List<ForeignKeyMeta> inferred = FkInference.infer(List.of(customers, orders));

        assertThat(inferred).hasSize(1);
        assertThat(inferred.get(0).childTable()).isEqualTo("orders");
        assertThat(inferred.get(0).parentTable()).isEqualTo("customers");
        assertThat(inferred.get(0).inferred()).isTrue();
    }

    @Test
    void skipsColumnsThatAreAlreadyDeclaredKeys() {
        ForeignKeyMeta declared = new ForeignKeyMeta("fk", "orders", List.of("customer_id"), "customers", List.of("id"), false);
        TableMeta customers = new TableMeta("customers", List.of(col("id")), List.of("id"), List.of(), List.of(), -1);
        TableMeta orders = new TableMeta("orders", List.of(col("id"), col("customer_id")), List.of("id"),
                List.of(declared), List.of(), -1);
        assertThat(FkInference.infer(List.of(customers, orders))).isEmpty();
    }
}
