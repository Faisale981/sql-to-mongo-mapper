package com.acme.mapper.introspect;

import java.util.List;
import java.util.TreeMap;

/** Collects the rows of a composite foreign key (one row per column) into a {@link ForeignKeyMeta}. */
final class ForeignKeyBuilder {
    private final String name;
    private final String childTable;
    private final String parentTable;
    private final TreeMap<Integer, String> childColumns = new TreeMap<>();
    private final TreeMap<Integer, String> parentColumns = new TreeMap<>();

    ForeignKeyBuilder(String name, String childTable, String parentTable) {
        this.name = name;
        this.childTable = childTable;
        this.parentTable = parentTable;
    }

    /** Adds one column pair at the given position (JDBC {@code KEY_SEQ}). */
    ForeignKeyBuilder add(int sequence, String childColumn, String parentColumn) {
        childColumns.put(sequence, childColumn);
        parentColumns.put(sequence, parentColumn);
        return this;
    }

    ForeignKeyMeta build() {
        return new ForeignKeyMeta(name, childTable, List.copyOf(childColumns.values()),
                parentTable, List.copyOf(parentColumns.values()), false);
    }
}
