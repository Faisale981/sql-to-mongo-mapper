package com.acme.mapper.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SqlIdentifiersTest {

    private final SqlIdentifiers ids = new SqlIdentifiers("\"", "public");

    @Test
    void quotesAndQualifiesNames() {
        assertThat(ids.quote("orders")).isEqualTo("\"orders\"");
        assertThat(ids.table("orders")).isEqualTo("\"public\".\"orders\"");
    }

    @Test
    void rejectsNamesThatCouldInjectSql() {
        assertThatThrownBy(() -> ids.quote("orders\"; DROP TABLE x; --")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ids.quote(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
