package com.acme.mapper.plan;

/**
 * One key of a MongoDB index.
 *
 * @param field     document path, for example {@code customer.id}
 * @param direction {@code 1} for ascending, {@code -1} for descending
 */
public record IndexKey(String field, int direction) {
}
