package com.acme.mapper.migrate;

import com.acme.mapper.config.MapperProperties;
import com.acme.mapper.plan.CollectionPlan;
import com.mongodb.MongoBulkWriteException;
import com.mongodb.bulk.BulkWriteError;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.BulkWriteOptions;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOneModel;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.WriteModel;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Copies the data of one collection from SQL to MongoDB.
 *
 * <p>Properties of the migration:
 * <ul>
 *   <li><b>Idempotent:</b> documents are written with {@code replaceOne ... upsert}, so a re-run does
 *       not create duplicates.</li>
 *   <li><b>Batched:</b> root rows are read by keyset pagination, related rows with {@code IN} queries.</li>
 *   <li><b>Fault tolerant:</b> documents rejected by the validator go to {@value #ERRORS_COLLECTION}
 *       and the run continues.</li>
 * </ul>
 */
@Service
public class MigrationService {

    /** Name of the dead-letter collection. */
    public static final String ERRORS_COLLECTION = "_migration_errors";

    private static final Logger log = LoggerFactory.getLogger(MigrationService.class);

    private final BatchLoader loader;
    private final DocumentBuilder builder;
    private final MongoTemplate mongo;
    private final MapperProperties properties;

    /**
     * Creates the service.
     *
     * @param loader     reads SQL rows
     * @param builder    assembles documents
     * @param mongo      template on the target database
     * @param properties application settings (batch size)
     */
    public MigrationService(BatchLoader loader, DocumentBuilder builder, MongoTemplate mongo,
                            MapperProperties properties) {
        this.loader = loader;
        this.builder = builder;
        this.mongo = mongo;
        this.properties = properties;
    }

    /**
     * Migrates one collection from the beginning of its root table.
     *
     * @param c the collection design (the collection must already exist)
     * @return counts and timing
     */
    public MigrationResult migrate(CollectionPlan c) {
        long started = System.nanoTime();
        int batchSize = properties.migrate().batchSize();
        MongoCollection<Document> target = mongo.getCollection(c.name());
        long written = 0;
        long failed = 0;
        Object afterKey = null;

        while (true) {
            List<Map<String, Object>> roots = loader.nextRootBatch(c, afterKey, batchSize);
            if (roots.isEmpty()) {
                break;
            }
            LoadedBatch loaded = loader.load(c, roots);
            List<Document> docs = new ArrayList<>(roots.size());
            List<WriteModel<Document>> operations = new ArrayList<>(roots.size());
            for (Map<String, Object> root : roots) {
                Document doc = builder.build(c, root, loaded);
                docs.add(doc);
                operations.add(new ReplaceOneModel<>(Filters.eq("_id", doc.get("_id")), doc,
                        new ReplaceOptions().upsert(true)));
            }
            try {
                target.bulkWrite(operations, new BulkWriteOptions().ordered(false));
                written += operations.size();
            } catch (MongoBulkWriteException e) {
                int bad = e.getWriteErrors().size();
                failed += bad;
                written += operations.size() - bad;
                deadLetter(c, docs, e);
            }
            afterKey = roots.get(roots.size() - 1).get(c.idFrom().get(0));
            log.info("{}: {} written, {} failed", c.name(), written, failed);
            if (roots.size() < batchSize) {
                break;
            }
        }
        return new MigrationResult(c.name(), written, failed, (System.nanoTime() - started) / 1_000_000);
    }

    private void deadLetter(CollectionPlan c, List<Document> docs, MongoBulkWriteException e) {
        List<Document> errors = new ArrayList<>();
        for (BulkWriteError error : e.getWriteErrors()) {
            Document failedDoc = docs.get(error.getIndex());
            errors.add(new Document("collection", c.name())
                    .append("sourceKey", String.valueOf(failedDoc.get("_id")))
                    .append("code", error.getCode())
                    .append("message", error.getMessage())
                    .append("at", java.util.Date.from(Instant.now())));
        }
        if (!errors.isEmpty()) {
            mongo.getCollection(ERRORS_COLLECTION).insertMany(errors);
        }
    }
}
