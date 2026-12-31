package com.acme.mapper.migrate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.springframework.stereotype.Component;

/**
 * Converts JDBC values to BSON friendly Java values, in one place so it can be tested thoroughly.
 *
 * <p>Money and other {@code DECIMAL} values become {@link Decimal128}, never {@code double}.
 * Zone-less timestamps are interpreted in the configured zone (UTC by default). Run the JVM with
 * {@code -Duser.timezone=UTC} so that JDBC timestamps are not shifted.
 */
@Component
public class TypeConverter {

    private final ZoneId zone;

    /** Creates a converter that interprets zone-less timestamps as UTC. */
    public TypeConverter() {
        this(ZoneOffset.UTC);
    }

    /**
     * Creates a converter with a specific zone.
     *
     * @param zone zone used for {@code TIMESTAMP} and {@code DATE} values that carry no zone
     */
    public TypeConverter(ZoneId zone) {
        this.zone = zone;
    }

    /**
     * Converts one value.
     *
     * @param value       value read from JDBC, may be {@code null}
     * @param logicalType target logical type, or {@code null} to convert by Java type only
     * @return the BSON friendly value, or {@code null} for {@code null}
     */
    public Object convert(Object value, String logicalType) {
        if (value == null) {
            return null;
        }
        Object v = normalize(value);
        if (logicalType == null || logicalType.isBlank()) {
            return v;
        }
        return switch (logicalType) {
            case "int" -> v instanceof Number n ? (Object) n.intValue() : v;
            case "long" -> v instanceof Number n ? (Object) n.longValue() : v;
            case "double" -> v instanceof Number n ? (Object) n.doubleValue() : v;
            case "decimal" -> v instanceof Decimal128 ? v : v instanceof Number n ? toDecimal(n) : v;
            case "bool" -> v instanceof Number n ? (Object) (n.intValue() != 0) : v;
            case "string" -> v instanceof String ? v : String.valueOf(v);
            case "binary" -> v instanceof byte[] b ? new Binary(b) : v;
            default -> v;
        };
    }

    private Object normalize(Object v) {
        if (v instanceof BigDecimal bd) {
            return new Decimal128(bd);
        }
        if (v instanceof java.sql.Timestamp ts) {
            return Date.from(ts.toLocalDateTime().atZone(zone).toInstant());
        }
        if (v instanceof java.sql.Date d) {
            return new Date(d.getTime());
        }
        if (v instanceof LocalDateTime ldt) {
            return Date.from(ldt.atZone(zone).toInstant());
        }
        if (v instanceof LocalDate ld) {
            return Date.from(ld.atStartOfDay(zone).toInstant());
        }
        if (v instanceof OffsetDateTime odt) {
            return Date.from(odt.toInstant());
        }
        if (v instanceof Instant instant) {
            return Date.from(instant);
        }
        if (v instanceof Date d && d.getClass() != Date.class) {
            return new Date(d.getTime());
        }
        if (v instanceof UUID uuid) {
            return uuid.toString();
        }
        if (v instanceof Number || v instanceof String || v instanceof Boolean || v instanceof Date
                || v instanceof byte[] || v instanceof Collection) {
            return v;
        }
        return v.toString();   // driver specific objects such as PostgreSQL json/jsonb
    }

    private static Decimal128 toDecimal(Number n) {
        return new Decimal128(n instanceof BigDecimal bd ? bd : new BigDecimal(n.toString()));
    }
}
