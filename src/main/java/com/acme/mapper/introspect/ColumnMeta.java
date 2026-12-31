package com.acme.mapper.introspect;

/**
 * Description of one table column.
 *
 * @param name     column name as stored in the database
 * @param sqlType  database specific type name, for example {@code VARCHAR}
 * @param jdbcType value of {@link java.sql.Types} for the column
 * @param size     declared column size (length or precision)
 * @param nullable {@code true} if the column accepts {@code NULL}
 */
public record ColumnMeta(String name, String sqlType, int jdbcType, int size, boolean nullable) {
}
