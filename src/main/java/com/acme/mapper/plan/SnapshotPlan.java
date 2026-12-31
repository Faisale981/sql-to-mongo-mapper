package com.acme.mapper.plan;

import java.util.List;

/**
 * Copies a few fields of a referenced row into the document (the "extended reference" pattern),
 * so that reads need no join.
 *
 * @param as        field name of the copied sub-document
 * @param fromTable referenced table the values are copied from
 * @param via       foreign key join: {@code fkTable} is the table holding the key (the root or an
 *                  embedded table) and {@code refTable} equals {@code fromTable}
 * @param fields    copied columns
 */
public record SnapshotPlan(String as, String fromTable, Join via, List<FieldMap> fields) {

    /** Normalises a missing field list to an empty list. */
    public SnapshotPlan {
        fields = fields == null ? List.of() : List.copyOf(fields);
    }
}
