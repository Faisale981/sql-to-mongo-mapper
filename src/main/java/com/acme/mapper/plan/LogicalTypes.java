package com.acme.mapper.plan;

import java.sql.Types;

/**
 * Database-independent type names used in plans, with the mapping from JDBC types and to BSON types.
 *
 * <p>Logical types: {@code string, int, long, decimal, double, bool, date, binary}.
 */
public final class LogicalTypes {

    private LogicalTypes() {
    }

    /**
     * Maps a {@link Types} constant to a logical type. Unknown types map to {@code string}.
     *
     * @param jdbcType a {@code java.sql.Types} value
     * @return the logical type name
     */
    public static String fromJdbc(int jdbcType) {
        return switch (jdbcType) {
            case Types.TINYINT, Types.SMALLINT, Types.INTEGER -> "int";
            case Types.BIGINT -> "long";
            case Types.DECIMAL, Types.NUMERIC -> "decimal";
            case Types.FLOAT, Types.REAL, Types.DOUBLE -> "double";
            case Types.BIT, Types.BOOLEAN -> "bool";
            case Types.DATE, Types.TIME, Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE,
                 Types.TIME_WITH_TIMEZONE -> "date";
            case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB -> "binary";
            default -> "string";
        };
    }

    /**
     * Maps a logical type to the BSON type name used in a {@code $jsonSchema} validator.
     *
     * @param logicalType a logical type, or {@code null}
     * @return the BSON type name, or {@code null} if the field should not be type-checked
     */
    public static String toBson(String logicalType) {
        if (logicalType == null) {
            return null;
        }
        return switch (logicalType) {
            case "string" -> "string";
            case "int" -> "int";
            case "long" -> "long";
            case "decimal" -> "decimal";
            case "double" -> "double";
            case "bool" -> "bool";
            case "date" -> "date";
            case "binary" -> "binData";
            default -> null;
        };
    }
}
