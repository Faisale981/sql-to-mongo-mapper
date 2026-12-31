package com.acme.mapper.plan;

import java.util.List;

/**
 * Embeds the rows of a child table in the parent document.
 *
 * @param as          field name of the sub-document or array
 * @param table       embedded child table
 * @param cardinality {@link Cardinality#ONE} or {@link Cardinality#MANY}
 * @param via         join where {@code fkTable} is the embedded table and {@code refTable} the root table
 * @param fields      columns of the child table copied into each element
 * @param snapshots   snapshots of rows referenced by the child (one level only)
 */
public record EmbedPlan(String as, String table, Cardinality cardinality, Join via,
                        List<FieldMap> fields, List<SnapshotPlan> snapshots) {

    /** Normalises missing lists to empty lists. */
    public EmbedPlan {
        fields = fields == null ? List.of() : List.copyOf(fields);
        snapshots = snapshots == null ? List.of() : List.copyOf(snapshots);
    }
}
