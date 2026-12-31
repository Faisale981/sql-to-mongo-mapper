package com.acme.mapper.profile;

import com.acme.mapper.introspect.ForeignKeyMeta;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Runs aggregate queries against the legacy database to measure the data.
 *
 * <p>Point the datasource at a read replica for large databases. All identifiers are quoted
 * through {@link SqlIdentifiers}.
 */
@Service
public class DataProfiler {

    private final JdbcTemplate jdbc;
    private final SqlIdentifiers ids;

    /**
     * Creates the profiler.
     *
     * @param jdbc template on the legacy database
     * @param ids  identifier quoting helper
     */
    public DataProfiler(JdbcTemplate jdbc, SqlIdentifiers ids) {
        this.jdbc = jdbc;
        this.ids = ids;
    }

    /**
     * Counts the rows of a table.
     *
     * @param table table name
     * @return the row count
     */
    public long countRows(String table) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM " + ids.table(table), Long.class);
        return n == null ? 0 : n;
    }

    /**
     * Measures the fan-out of a single-column foreign key.
     *
     * @param fk the foreign key (must have exactly one column)
     * @return the measured relationship statistics
     */
    public RelationshipProfile profile(ForeignKeyMeta fk) {
        String child = ids.table(fk.childTable());
        String column = ids.quote(fk.childColumns().get(0));
        long parents = countRows(fk.parentTable());
        long children = countRows(fk.childTable());
        Long max = jdbc.queryForObject("SELECT COALESCE(MAX(cnt), 0) FROM (SELECT COUNT(*) AS cnt FROM "
                + child + " WHERE " + column + " IS NOT NULL GROUP BY " + column + ") t", Long.class);
        double avg = parents == 0 ? 0 : (double) children / parents;
        return new RelationshipProfile(fk.parentTable(), fk.childTable(), fk.childColumns().get(0),
                parents, children, avg, max == null ? 0 : max, fk.inferred());
    }

    /**
     * Counts child rows whose foreign key value points to a parent row that does not exist.
     *
     * @param childTable   table holding the foreign key
     * @param childColumn  foreign key column
     * @param parentTable  referenced table
     * @param parentColumn referenced column
     * @return the number of orphan rows
     */
    public long countOrphans(String childTable, String childColumn, String parentTable, String parentColumn) {
        String sql = "SELECT COUNT(*) FROM " + ids.table(childTable) + " c WHERE c." + ids.quote(childColumn)
                + " IS NOT NULL AND NOT EXISTS (SELECT 1 FROM " + ids.table(parentTable) + " p WHERE p."
                + ids.quote(parentColumn) + " = c." + ids.quote(childColumn) + ")";
        Long n = jdbc.queryForObject(sql, Long.class);
        return n == null ? 0 : n;
    }

    /**
     * Checks that a (possibly inferred) foreign key holds for all data.
     *
     * @param fk a single-column foreign key
     * @return {@code true} if there are no orphan rows
     */
    public boolean hasNoOrphans(ForeignKeyMeta fk) {
        return countOrphans(fk.childTable(), fk.childColumns().get(0), fk.parentTable(), fk.parentColumns().get(0)) == 0;
    }

    /**
     * Counts child rows that have an existing parent row.
     *
     * @param childTable   table holding the foreign key
     * @param childColumn  foreign key column
     * @param parentTable  referenced table
     * @param parentColumn referenced column
     * @return the number of child rows with a parent
     */
    public long countChildrenWithParent(String childTable, String childColumn, String parentTable, String parentColumn) {
        String sql = "SELECT COUNT(*) FROM " + ids.table(childTable) + " c WHERE EXISTS (SELECT 1 FROM "
                + ids.table(parentTable) + " p WHERE p." + ids.quote(parentColumn) + " = c." + ids.quote(childColumn) + ")";
        Long n = jdbc.queryForObject(sql, Long.class);
        return n == null ? 0 : n;
    }
}
