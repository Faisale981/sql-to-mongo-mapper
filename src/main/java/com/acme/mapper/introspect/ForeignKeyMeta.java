package com.acme.mapper.introspect;

import java.util.List;

/**
 * A foreign key from a child table to a parent table.
 *
 * @param name          constraint name (synthetic for inferred keys)
 * @param childTable    table that holds the foreign key columns
 * @param childColumns  foreign key columns in key order
 * @param parentTable   referenced table
 * @param parentColumns referenced columns in key order
 * @param inferred      {@code true} if the key was guessed from naming conventions rather than declared
 */
public record ForeignKeyMeta(String name, String childTable, List<String> childColumns,
                             String parentTable, List<String> parentColumns, boolean inferred) {
}
