package com.acme.mapper.generate;

import com.acme.mapper.plan.Cardinality;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.FieldMap;
import com.acme.mapper.plan.IndexKey;
import com.acme.mapper.plan.IndexPlan;
import com.acme.mapper.plan.LogicalTypes;
import com.acme.mapper.plan.MappingPlan;
import com.acme.mapper.plan.SnapshotPlan;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.ValidationAction;
import com.mongodb.client.model.ValidationLevel;
import com.mongodb.client.model.ValidationOptions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Creates the MongoDB collections of an approved plan and, after the data load, their indexes.
 *
 * <p>Collections get a strict {@code $jsonSchema} validator with action {@code error}, so a
 * document that does not match the plan fails loudly during migration instead of silently
 * polluting the collection.
 */
@Service
public class CollectionGenerator {

    private final MongoTemplate mongo;

    /**
     * Creates the generator.
     *
     * @param mongo template on the target database
     */
    public CollectionGenerator(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * Creates every collection of the plan, each with its validator. Indexes are created later.
     *
     * @param plan an approved plan
     * @throws IllegalStateException if a collection already exists
     */
    public void applyAll(MappingPlan plan) {
        for (CollectionPlan c : plan.collections()) {
            if (mongo.collectionExists(c.name())) {
                throw new IllegalStateException("Collection already exists: " + c.name());
            }
        }
        plan.collections().forEach(this::apply);
    }

    /**
     * Creates one collection with its validator.
     *
     * @param c the collection design
     */
    public void apply(CollectionPlan c) {
        CreateCollectionOptions options = new CreateCollectionOptions().validationOptions(
                new ValidationOptions()
                        .validator(new Document("$jsonSchema", rootSchema(c)))
                        .validationLevel(ValidationLevel.STRICT)
                        .validationAction(ValidationAction.ERROR));
        mongo.getDb().createCollection(c.name(), options);
    }

    /**
     * Creates all indexes of the plan. Call this after the bulk load, which is faster than loading
     * into an indexed collection.
     *
     * @param plan the plan
     */
    public void createIndexes(MappingPlan plan) {
        for (CollectionPlan c : plan.collections()) {
            for (IndexPlan index : c.indexes()) {
                Document keys = new Document();
                for (IndexKey key : index.keys()) {
                    keys.append(key.field(), key.direction());
                }
                mongo.getCollection(c.name()).createIndex(keys, new IndexOptions().unique(index.unique()));
            }
        }
    }

    /**
     * Builds the {@code $jsonSchema} of a collection. Package-private for testing.
     *
     * @param c the collection design
     * @return the schema document
     */
    Document rootSchema(CollectionPlan c) {
        Document schema = objectSchema(c.fields());
        Document properties = (Document) schema.get("properties");
        List<String> required = new ArrayList<>(schema.containsKey("required") ? schema.getList("required", String.class) : List.of());
        for (SnapshotPlan s : c.snapshots()) {
            Document snapshot = objectSchema(s.fields());
            snapshot.put("bsonType", Arrays.asList("object", "null"));
            properties.put(s.as(), snapshot);
        }
        for (EmbedPlan e : c.embeds()) {
            Document element = embeddedElementSchema(e);
            if (e.cardinality() == Cardinality.MANY) {
                properties.put(e.as(), new Document("bsonType", "array").append("items", element));
                required.add(e.as());
            } else {
                properties.put(e.as(), element);
            }
        }
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }

    private Document embeddedElementSchema(EmbedPlan e) {
        Document element = objectSchema(e.fields());
        Document properties = (Document) element.get("properties");
        for (SnapshotPlan s : e.snapshots()) {
            Document snapshot = objectSchema(s.fields());
            snapshot.put("bsonType", Arrays.asList("object", "null"));
            properties.put(s.as(), snapshot);
        }
        return element;
    }

    private Document objectSchema(List<FieldMap> fields) {
        Document properties = new Document();
        List<String> required = new ArrayList<>();
        for (FieldMap f : fields) {
            Document property = new Document();
            String bson = LogicalTypes.toBson(f.type());
            if (bson != null) {
                property.append("bsonType", bson);
            }
            properties.append(f.as(), property);
            if (f.required()) {
                required.add(f.as());
            }
        }
        Document schema = new Document("bsonType", "object").append("properties", properties);
        if (!required.isEmpty()) {
            schema.append("required", required);   // MongoDB rejects an empty "required" array
        }
        return schema;
    }
}
