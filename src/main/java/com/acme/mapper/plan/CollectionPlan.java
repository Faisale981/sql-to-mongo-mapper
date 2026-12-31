package com.acme.mapper.plan;

import java.util.List;

/**
 * Design of one MongoDB collection.
 *
 * @param name      collection name
 * @param rootTable table whose rows become the top-level documents
 * @param idFrom    primary key column used as {@code _id}; exactly one column is supported
 * @param fields    root-level columns copied into the document
 * @param snapshots read-mostly fields copied from referenced tables
 * @param embeds    child tables embedded in the document
 * @param indexes   indexes to build
 * @param rationale short explanation of the design, written by the AI for the reviewer
 */
public record CollectionPlan(String name, String rootTable, List<String> idFrom, List<FieldMap> fields,
                             List<SnapshotPlan> snapshots, List<EmbedPlan> embeds,
                             List<IndexPlan> indexes, String rationale) {

    /** Normalises missing lists to empty lists. */
    public CollectionPlan {
        idFrom = idFrom == null ? List.of() : List.copyOf(idFrom);
        fields = fields == null ? List.of() : List.copyOf(fields);
        snapshots = snapshots == null ? List.of() : List.copyOf(snapshots);
        embeds = embeds == null ? List.of() : List.copyOf(embeds);
        indexes = indexes == null ? List.of() : List.copyOf(indexes);
    }
}
