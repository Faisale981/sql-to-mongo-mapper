package com.acme.mapper.plan;

import com.acme.mapper.config.MapperProperties;
import com.acme.mapper.introspect.FkInference;
import com.acme.mapper.introspect.ForeignKeyMeta;
import com.acme.mapper.introspect.SchemaIntrospector;
import com.acme.mapper.introspect.TableMeta;
import com.acme.mapper.profile.DataProfiler;
import com.acme.mapper.profile.RelationshipProfile;
import com.acme.mapper.profile.SizeEstimator;
import com.acme.mapper.reason.EmbeddingPattern;
import com.acme.mapper.reason.RuleEngine;
import com.acme.mapper.reason.SchemaContext;
import com.acme.mapper.reason.WorkloadProvider;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs the first three stages (introspect, infer keys, profile) and packages the result as a
 * {@link SchemaContext} for the AI and the validator.
 */
@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    private final SchemaIntrospector introspector;
    private final DataProfiler profiler;
    private final RuleEngine rules;
    private final WorkloadProvider workload;
    private final MapperProperties properties;

    /**
     * Creates the service.
     *
     * @param introspector reads the SQL metadata
     * @param profiler     measures the data
     * @param rules        suggests patterns for clear-cut relationships
     * @param workload     optional knowledge about the query workload
     * @param properties   application settings
     */
    public AnalysisService(SchemaIntrospector introspector, DataProfiler profiler, RuleEngine rules,
                           WorkloadProvider workload, MapperProperties properties) {
        this.introspector = introspector;
        this.profiler = profiler;
        this.rules = rules;
        this.workload = workload;
        this.properties = properties;
    }

    /**
     * Analyses the configured schema.
     *
     * @param notes optional business context for the AI (for example the most important screens), may be {@code null}
     * @return the schema context
     */
    public SchemaContext buildContext(String notes) {
        String schema = properties.schema();
        List<TableMeta> tables = introspector.introspect(schema);

        Map<String, List<ForeignKeyMeta>> inferred = new HashMap<>();
        for (ForeignKeyMeta fk : FkInference.infer(tables)) {
            if (profiler.hasNoOrphans(fk)) {
                inferred.computeIfAbsent(fk.childTable(), k -> new ArrayList<>()).add(fk);
            } else {
                log.info("Ignoring inferred key {}: the data has orphan rows", fk.name());
            }
        }

        List<TableMeta> enriched = new ArrayList<>();
        Map<String, Double> rowBytes = new LinkedHashMap<>();
        for (TableMeta t : tables) {
            List<ForeignKeyMeta> fks = new ArrayList<>(t.foreignKeys());
            fks.addAll(inferred.getOrDefault(t.name(), List.of()));
            TableMeta e = t.withForeignKeys(fks).withRowCount(profiler.countRows(t.name()));
            enriched.add(e);
            rowBytes.put(e.name(), SizeEstimator.estimateRowBytes(e));
        }

        List<RelationshipProfile> relationships = new ArrayList<>();
        Map<String, EmbeddingPattern> hints = new LinkedHashMap<>();
        for (TableMeta t : enriched) {
            for (ForeignKeyMeta fk : t.foreignKeys()) {
                if (fk.childColumns().size() != 1) {
                    log.warn("Skipping composite foreign key {} (not supported)", fk.name());
                    continue;
                }
                RelationshipProfile profile = profiler.profile(fk);
                relationships.add(profile);
                hints.put(fk.childTable() + "." + fk.childColumns().get(0) + " -> " + fk.parentTable(),
                        rules.suggest(profile, workload.readTogetherRatio(fk.parentTable(), fk.childTable())));
            }
        }
        return new SchemaContext(schema, notes, enriched, relationships, hints, rowBytes, properties.limits());
    }
}
