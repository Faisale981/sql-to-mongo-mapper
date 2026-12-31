package com.acme.mapper.migrate;

/**
 * Outcome of migrating one collection.
 *
 * @param collection collection name
 * @param written    documents written successfully
 * @param failed     documents rejected (see the {@code _migration_errors} collection)
 * @param durationMs wall-clock time in milliseconds
 */
public record MigrationResult(String collection, long written, long failed, long durationMs) {
}
