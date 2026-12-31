package com.acme.mapper.plan;

import java.util.List;

/**
 * The complete proposal: the collections to create and the tables that are intentionally not mapped.
 * Every table of the schema must appear exactly in one of the two places (as a root, an embed, a
 * snapshot source, or in {@code unmapped}).
 *
 * @param collections collection designs
 * @param unmapped    tables that are not migrated
 */
public record MappingPlan(List<CollectionPlan> collections, List<Unmapped> unmapped) {

    /** Normalises missing lists to empty lists. */
    public MappingPlan {
        collections = collections == null ? List.of() : List.copyOf(collections);
        unmapped = unmapped == null ? List.of() : List.copyOf(unmapped);
    }
}
