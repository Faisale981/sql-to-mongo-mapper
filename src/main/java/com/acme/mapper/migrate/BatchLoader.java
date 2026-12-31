package com.acme.mapper.migrate;

import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.Join;
import com.acme.mapper.plan.SnapshotPlan;
import com.acme.mapper.profile.SqlIdentifiers;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

/**
 * Reads root rows with keyset pagination and loads their embedded children and snapshot sources
 * with one {@code IN} query per table and batch. This avoids both the N+1 query problem and
 * long-running cursors.
 */
@Component
public class BatchLoader {

    /** Rows per {@code IN} list; stays below common driver parameter limits. */
    static final int IN_CHUNK = 500;

    private static final RowMapper<Map<String, Object>> ROWS = JdbcRows::map;

    private final JdbcTemplate jdbc;
    private final SqlIdentifiers ids;

    /**
     * Creates the loader.
     *
     * @param jdbc template on the legacy database
     * @param ids  identifier quoting helper
     */
    public BatchLoader(JdbcTemplate jdbc, SqlIdentifiers ids) {
        this.jdbc = jdbc;
        this.ids = ids;
    }

    /**
     * Reads the next page of root rows in primary key order.
     *
     * @param c        the collection design
     * @param afterKey last key of the previous page, or {@code null} for the first page
     * @param size     maximum number of rows
     * @return up to {@code size} rows; empty when the table is exhausted
     */
    public List<Map<String, Object>> nextRootBatch(CollectionPlan c, Object afterKey, int size) {
        JdbcTemplate paged = new JdbcTemplate(jdbc.getDataSource());
        paged.setMaxRows(size);
        paged.setFetchSize(size);
        String key = ids.quote(c.idFrom().get(0));
        String sql = "SELECT * FROM " + ids.table(c.rootTable())
                + (afterKey == null ? "" : " WHERE " + key + " > ?") + " ORDER BY " + key;
        return afterKey == null ? paged.query(sql, ROWS) : paged.query(sql, ROWS, afterKey);
    }

    /**
     * Reads specific root rows by key.
     *
     * @param c    the collection design
     * @param keys primary key values
     * @return the matching rows
     */
    public List<Map<String, Object>> rootsByKeys(CollectionPlan c, Collection<?> keys) {
        return fetchIn(c.rootTable(), c.idFrom().get(0), new ArrayList<>(keys));
    }

    /**
     * Loads everything needed to assemble the documents of a batch of root rows.
     *
     * @param c     the collection design
     * @param roots the root rows
     * @return the related rows, grouped for in-memory assembly
     */
    public LoadedBatch load(CollectionPlan c, List<Map<String, Object>> roots) {
        Map<String, Map<String, List<Map<String, Object>>>> children = new HashMap<>();
        Map<String, Map<String, Map<String, Object>>> lookups = new HashMap<>();

        for (SnapshotPlan s : c.snapshots()) {
            lookups.put(s.as(), fetchLookup(s, valuesOf(roots, s.via().fkColumn())));
        }
        for (EmbedPlan e : c.embeds()) {
            Join j = e.via();
            List<Map<String, Object>> rows = fetchIn(j.fkTable(), j.fkColumn(), valuesOf(roots, j.refColumn()));
            Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
            for (Map<String, Object> row : rows) {
                Object parent = row.get(j.fkColumn());
                if (parent != null) {
                    grouped.computeIfAbsent(KeyNormalizer.norm(parent), k -> new ArrayList<>()).add(row);
                }
            }
            children.put(e.as(), grouped);
            for (SnapshotPlan s : e.snapshots()) {
                lookups.put(e.as() + "." + s.as(), fetchLookup(s, valuesOf(rows, s.via().fkColumn())));
            }
        }
        return new LoadedBatch(children, lookups);
    }

    private Map<String, Map<String, Object>> fetchLookup(SnapshotPlan s, List<Object> keys) {
        Map<String, Map<String, Object>> byKey = new HashMap<>();
        for (Map<String, Object> row : fetchIn(s.fromTable(), s.via().refColumn(), keys)) {
            Object key = row.get(s.via().refColumn());
            if (key != null) {
                byKey.put(KeyNormalizer.norm(key), row);
            }
        }
        return byKey;
    }

    private List<Map<String, Object>> fetchIn(String table, String column, List<Object> keys) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < keys.size(); i += IN_CHUNK) {
            List<Object> chunk = keys.subList(i, Math.min(i + IN_CHUNK, keys.size()));
            String sql = "SELECT * FROM " + ids.table(table) + " WHERE " + ids.quote(column) + " IN ("
                    + String.join(",", Collections.nCopies(chunk.size(), "?")) + ")";
            out.addAll(jdbc.query(sql, ROWS, chunk.toArray()));
        }
        return out;
    }

    private static List<Object> valuesOf(List<Map<String, Object>> rows, String column) {
        Map<String, Object> distinct = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Object value = row.get(column);
            if (value != null) {
                distinct.putIfAbsent(KeyNormalizer.norm(value), value);
            }
        }
        return new ArrayList<>(distinct.values());
    }
}
