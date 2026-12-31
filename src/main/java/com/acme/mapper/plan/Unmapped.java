package com.acme.mapper.plan;

/**
 * A table deliberately left out of every collection.
 *
 * @param table  table name
 * @param reason why it is not mapped (for example "archive data, keep in SQL")
 */
public record Unmapped(String table, String reason) {
}
