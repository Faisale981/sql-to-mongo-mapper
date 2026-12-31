package com.acme.mapper.reason;

import java.util.OptionalDouble;

/**
 * Supplies knowledge about the application's query workload. Workload is the strongest signal for
 * deciding what to embed. Implement this interface to feed in slow-query logs or APM data.
 */
@FunctionalInterface
public interface WorkloadProvider {

    /**
     * Returns the share of queries that read both tables together.
     *
     * @param parentTable referenced table
     * @param childTable  table holding the foreign key
     * @return a value between 0 and 1, or empty if unknown
     */
    OptionalDouble readTogetherRatio(String parentTable, String childTable);
}
