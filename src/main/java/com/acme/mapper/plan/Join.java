package com.acme.mapper.plan;

/**
 * Describes one foreign key join. The <em>fk</em> side always holds the foreign key and the
 * <em>ref</em> side is the referenced key, regardless of which table is embedded.
 *
 * @param fkTable   table that holds the foreign key
 * @param fkColumn  foreign key column
 * @param refTable  referenced table
 * @param refColumn referenced column (usually the primary key)
 */
public record Join(String fkTable, String fkColumn, String refTable, String refColumn) {
}
