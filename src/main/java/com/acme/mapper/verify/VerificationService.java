package com.acme.mapper.verify;

import com.acme.mapper.migrate.BatchLoader;
import com.acme.mapper.migrate.DocumentBuilder;
import com.acme.mapper.migrate.LoadedBatch;
import com.acme.mapper.plan.Cardinality;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.Join;
import com.acme.mapper.profile.DataProfiler;
import com.acme.mapper.profile.SqlIdentifiers;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Accumulators;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Compares the migrated collections with the SQL source: row counts, embedded element counts,
 * orphan rows, and a random sample of documents rebuilt from SQL.
 *
 * <p>Extend this class with business checks such as {@code SUM(total)} per month or your most
 * important queries run on both sides.
 */
@Service
public class VerificationService {

    private static final int SAMPLE_SIZE = 100;

    private final JdbcTemplate jdbc;
    private final MongoTemplate mongo;
    private final SqlIdentifiers ids;
    private final DataProfiler profiler;
    private final BatchLoader loader;
    private final DocumentBuilder builder;

    /**
     * Creates the service.
     *
     * @param jdbc     template on the legacy database
     * @param mongo    template on the target database
     * @param ids      identifier quoting helper
     * @param profiler SQL aggregate queries
     * @param loader   reads SQL rows
     * @param builder  assembles documents
     */
    public VerificationService(JdbcTemplate jdbc, MongoTemplate mongo, SqlIdentifiers ids,
                               DataProfiler profiler, BatchLoader loader, DocumentBuilder builder) {
        this.jdbc = jdbc;
        this.mongo = mongo;
        this.ids = ids;
        this.profiler = profiler;
        this.loader = loader;
        this.builder = builder;
    }

    /**
     * Verifies one migrated collection.
     *
     * @param c the collection design
     * @return the report
     */
    public VerificationReport verify(CollectionPlan c) {
        MongoCollection<Document> col = mongo.getCollection(c.name());
        List<String> issues = new ArrayList<>();

        Long sqlRoot = jdbc.queryForObject("SELECT COUNT(*) FROM " + ids.table(c.rootTable()), Long.class);
        long sqlCount = sqlRoot == null ? 0 : sqlRoot;
        long mongoCount = col.countDocuments();
        if (sqlCount != mongoCount) {
            issues.add("Root count differs: SQL " + sqlCount + " vs MongoDB " + mongoCount);
        }

        Map<String, Long> deltas = new LinkedHashMap<>();
        Map<String, Long> orphans = new LinkedHashMap<>();
        for (EmbedPlan e : c.embeds()) {
            Join j = e.via();
            long expected = profiler.countChildrenWithParent(j.fkTable(), j.fkColumn(), j.refTable(), j.refColumn());
            long actual = embeddedCount(col, e);
            deltas.put(e.as(), actual - expected);
            long orphan = profiler.countOrphans(j.fkTable(), j.fkColumn(), j.refTable(), j.refColumn());
            orphans.put(e.as(), orphan);
            if (actual != expected) {
                issues.add("Embedded '" + e.as() + "': expected " + expected + " elements, found " + actual);
            }
        }

        long checked = 0;
        long mismatches = 0;
        for (Document stored : col.aggregate(List.of(Aggregates.sample(SAMPLE_SIZE)))) {
            checked++;
            if (!matchesSource(c, stored)) {
                mismatches++;
            }
        }
        if (mismatches > 0) {
            issues.add(mismatches + " of " + checked + " sampled documents differ from a rebuild from SQL");
        }
        return new VerificationReport(c.name(), sqlCount, mongoCount, deltas, orphans, checked, mismatches,
                issues, issues.isEmpty());
    }

    private long embeddedCount(MongoCollection<Document> col, EmbedPlan e) {
        if (e.cardinality() == Cardinality.ONE) {
            return col.countDocuments(Filters.exists(e.as()));
        }
        Document size = new Document("$size", new Document("$ifNull", Arrays.asList("$" + e.as(), List.of())));
        List<Bson> pipeline = List.of(Aggregates.group(null, Accumulators.sum("n", size)));
        Document result = col.aggregate(pipeline).first();
        return result == null ? 0 : ((Number) result.get("n")).longValue();
    }

    private boolean matchesSource(CollectionPlan c, Document stored) {
        List<Map<String, Object>> roots = loader.rootsByKeys(c, List.of(stored.get("_id")));
        if (roots.isEmpty()) {
            return false;
        }
        LoadedBatch loaded = loader.load(c, roots);
        Document rebuilt = builder.build(c, roots.get(0), loaded);
        return canonical(rebuilt).equals(canonical(stored));
    }

    /** Order-insensitive text form: map keys sorted, array elements sorted. Package-private for testing. */
    static String canonical(Object value) {
        if (value instanceof Map<?, ?> map) {
            return new TreeMap<>(map.entrySet().stream()
                    .collect(Collectors.toMap(en -> String.valueOf(en.getKey()), en -> canonical(en.getValue()))))
                    .toString();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(VerificationService::canonical).sorted().collect(Collectors.toList()).toString();
        }
        return String.valueOf(value);
    }
}
