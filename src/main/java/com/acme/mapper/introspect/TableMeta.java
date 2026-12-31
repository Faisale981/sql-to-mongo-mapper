package com.acme.mapper.introspect;

import java.util.List;

/**
 * Description of one SQL table.
 *
 * @param name        table name
 * @param columns     all columns
 * @param primaryKey  primary key columns in key order (empty if none)
 * @param foreignKeys declared and inferred foreign keys held by this table
 * @param indexes     indexes on the table
 * @param rowCount    number of rows, or {@code -1} if not profiled yet
 */
public record TableMeta(String name, List<ColumnMeta> columns, List<String> primaryKey,
                        List<ForeignKeyMeta> foreignKeys, List<IndexMeta> indexes, long rowCount) {

    /**
     * Returns a copy with a different row count.
     *
     * @param count the profiled row count
     * @return the updated copy
     */
    public TableMeta withRowCount(long count) {
        return new TableMeta(name, columns, primaryKey, foreignKeys, indexes, count);
    }

    /**
     * Returns a copy with a different list of foreign keys.
     *
     * @param fks the new foreign keys
     * @return the updated copy
     */
    public TableMeta withForeignKeys(List<ForeignKeyMeta> fks) {
        return new TableMeta(name, columns, primaryKey, List.copyOf(fks), indexes, rowCount);
    }
}
