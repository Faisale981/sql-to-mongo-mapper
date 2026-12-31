package com.acme.mapper.introspect;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.sql.DataSource;
import org.springframework.stereotype.Service;

/**
 * Reads tables, columns, keys and indexes through standard JDBC {@link DatabaseMetaData}, so it
 * works with any JDBC compliant relational database.
 *
 * <p>The connection should use a read-only account. The introspector never modifies the database.
 */
@Service
public class SchemaIntrospector {

    private final DataSource dataSource;

    /**
     * Creates the introspector.
     *
     * @param dataSource the legacy database
     */
    public SchemaIntrospector(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Reads every base table in the given schema.
     *
     * @param schema schema name, as understood by the JDBC driver
     * @return one {@link TableMeta} per table, with {@code rowCount == -1}
     * @throws SchemaIntrospectionException if the metadata cannot be read
     */
    public List<TableMeta> introspect(String schema) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData md = connection.getMetaData();
            List<String> names = new ArrayList<>();
            try (ResultSet rs = md.getTables(null, schema, "%", new String[] {"TABLE"})) {
                while (rs.next()) {
                    names.add(rs.getString("TABLE_NAME"));
                }
            }
            List<TableMeta> tables = new ArrayList<>();
            for (String name : names) {
                tables.add(readTable(md, schema, name));
            }
            return tables;
        } catch (SQLException e) {
            throw new SchemaIntrospectionException("Could not read metadata of schema '" + schema + "'", e);
        }
    }

    private TableMeta readTable(DatabaseMetaData md, String schema, String table) throws SQLException {
        List<ColumnMeta> columns = new ArrayList<>();
        try (ResultSet rs = md.getColumns(null, schema, table, "%")) {
            while (rs.next()) {
                columns.add(new ColumnMeta(rs.getString("COLUMN_NAME"), rs.getString("TYPE_NAME"),
                        rs.getInt("DATA_TYPE"), rs.getInt("COLUMN_SIZE"),
                        rs.getInt("NULLABLE") == DatabaseMetaData.columnNullable));
            }
        }

        TreeMap<Integer, String> primaryKey = new TreeMap<>();
        try (ResultSet rs = md.getPrimaryKeys(null, schema, table)) {
            while (rs.next()) {
                primaryKey.put(rs.getInt("KEY_SEQ"), rs.getString("COLUMN_NAME"));
            }
        }

        // One result row per key column: group them by constraint name to support composite keys.
        Map<String, ForeignKeyBuilder> foreignKeys = new LinkedHashMap<>();
        try (ResultSet rs = md.getImportedKeys(null, schema, table)) {
            while (rs.next()) {
                String parentTable = rs.getString("PKTABLE_NAME");
                String fkName = rs.getString("FK_NAME");
                String key = fkName != null ? fkName : "fk_" + table + "_" + parentTable;
                int sequence = rs.getInt("KEY_SEQ");
                String childColumn = rs.getString("FKCOLUMN_NAME");
                String parentColumn = rs.getString("PKCOLUMN_NAME");
                foreignKeys.computeIfAbsent(key, k -> new ForeignKeyBuilder(k, table, parentTable))
                        .add(sequence, childColumn, parentColumn);
            }
        }

        Map<String, List<String>> indexColumns = new LinkedHashMap<>();
        Map<String, Boolean> unique = new HashMap<>();
        try (ResultSet rs = md.getIndexInfo(null, schema, table, false, true)) {
            while (rs.next()) {
                String indexName = rs.getString("INDEX_NAME");
                if (indexName == null || rs.getShort("TYPE") == DatabaseMetaData.tableIndexStatistic) {
                    continue;
                }
                indexColumns.computeIfAbsent(indexName, k -> new ArrayList<>()).add(rs.getString("COLUMN_NAME"));
                unique.put(indexName, !rs.getBoolean("NON_UNIQUE"));
            }
        }
        List<IndexMeta> indexes = indexColumns.entrySet().stream()
                .map(e -> new IndexMeta(e.getKey(), unique.get(e.getKey()), List.copyOf(e.getValue())))
                .toList();

        return new TableMeta(table, List.copyOf(columns), List.copyOf(primaryKey.values()),
                foreignKeys.values().stream().map(ForeignKeyBuilder::build).toList(), indexes, -1);
    }
}
