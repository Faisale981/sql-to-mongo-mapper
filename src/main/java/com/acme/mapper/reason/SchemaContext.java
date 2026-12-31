package com.acme.mapper.reason;

import com.acme.mapper.config.MapperProperties;
import com.acme.mapper.introspect.ColumnMeta;
import com.acme.mapper.introspect.TableMeta;
import com.acme.mapper.profile.RelationshipProfile;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Everything the AI and the validator know about the legacy schema: structure, measured
 * statistics, rule hints and limits. It is serialised to JSON and sent to the LLM.
 *
 * @param schema        analysed SQL schema
 * @param notes         free-text business context from the person who started the analysis
 * @param tables        all tables with keys, indexes and row counts
 * @param relationships measured foreign key statistics
 * @param ruleHints     rules engine suggestion per relationship, keyed {@code child.column -> parent}
 * @param avgRowBytes   estimated BSON bytes per row, per table
 * @param limits        validation limits the plan must respect
 */
public record SchemaContext(String schema, String notes, List<TableMeta> tables,
                            List<RelationshipProfile> relationships, Map<String, EmbeddingPattern> ruleHints,
                            Map<String, Double> avgRowBytes, MapperProperties.Limits limits) {

    /**
     * Finds a table, ignoring case.
     *
     * @param name table name
     * @return the table, if present
     */
    public Optional<TableMeta> table(String name) {
        return tables.stream().filter(t -> t.name().equalsIgnoreCase(name)).findFirst();
    }

    /**
     * Tells whether a table exists.
     *
     * @param name table name
     * @return {@code true} if the table was introspected
     */
    public boolean hasTable(String name) {
        return name != null && table(name).isPresent();
    }

    /**
     * Tells whether a column exists, ignoring case.
     *
     * @param table  table name
     * @param column column name
     * @return {@code true} if both exist
     */
    public boolean hasColumn(String table, String column) {
        return column != null && table(table).stream()
                .flatMap(t -> t.columns().stream())
                .map(ColumnMeta::name)
                .anyMatch(column::equalsIgnoreCase);
    }

    /**
     * Returns all table names.
     *
     * @return names in introspection order
     */
    public Set<String> allTables() {
        Set<String> names = new LinkedHashSet<>();
        tables.forEach(t -> names.add(t.name()));
        return names;
    }

    /**
     * Finds the measured relationship behind a join.
     *
     * @param childTable  table holding the foreign key
     * @param childColumn foreign key column
     * @param parentTable referenced table
     * @return the profile, or empty if the join is not backed by a declared or inferred foreign key
     */
    public Optional<RelationshipProfile> relationship(String childTable, String childColumn, String parentTable) {
        return relationships.stream()
                .filter(r -> r.childTable().equalsIgnoreCase(childTable)
                        && r.fkColumn().equalsIgnoreCase(childColumn)
                        && r.parentTable().equalsIgnoreCase(parentTable))
                .findFirst();
    }

    /**
     * Returns the estimated row size of a table.
     *
     * @param table table name
     * @return estimated bytes, or 256 if unknown
     */
    public double avgRowBytes(String table) {
        return avgRowBytes.getOrDefault(table, 256.0);
    }
}
