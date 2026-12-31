package com.acme.mapper.migrate;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;

class TypeConverterTest {

    private final TypeConverter converter = new TypeConverter();

    @Test
    void decimalsBecomeDecimal128() {
        assertThat(converter.convert(new BigDecimal("45.00"), "decimal"))
                .isEqualTo(new Decimal128(new BigDecimal("45.00")));
    }

    @Test
    void timestampsKeepTheirWallClockInUtc() {
        Timestamp ts = Timestamp.valueOf(LocalDateTime.of(2026, 11, 30, 9, 15));
        assertThat(converter.convert(ts, "date")).isEqualTo(Date.from(java.time.Instant.parse("2026-11-30T09:15:00Z")));
    }

    @Test
    void localDatesBecomeMidnightUtc() {
        assertThat(converter.convert(LocalDate.of(2026, 1, 2), "date"))
                .isEqualTo(Date.from(java.time.Instant.parse("2026-01-02T00:00:00Z")));
    }

    @Test
    void numbersAreCoercedToTheLogicalType() {
        assertThat(converter.convert(7, "long")).isEqualTo(7L);
        assertThat(converter.convert(7L, "int")).isEqualTo(7);
        assertThat(converter.convert(1, "bool")).isEqualTo(true);
    }

    @Test
    void uuidsBecomeStringsAndNullsStayNull() {
        UUID id = UUID.randomUUID();
        assertThat(converter.convert(id, "string")).isEqualTo(id.toString());
        assertThat(converter.convert(null, "int")).isNull();
    }
}
