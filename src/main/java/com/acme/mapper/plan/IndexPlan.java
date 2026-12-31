package com.acme.mapper.plan;

import java.util.List;

/**
 * A MongoDB index to create after the data is loaded.
 *
 * @param keys   ordered index keys
 * @param unique whether the index enforces uniqueness
 */
public record IndexPlan(List<IndexKey> keys, boolean unique) {

    /** Normalises a missing key list to an empty list. */
    public IndexPlan {
        keys = keys == null ? List.of() : List.copyOf(keys);
    }
}
