package com.acme.mapper.migrate;

import com.acme.mapper.plan.Cardinality;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.FieldMap;
import com.acme.mapper.plan.SnapshotPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * Assembles one MongoDB document from a root row and the rows loaded for it. This class is pure
 * (no I/O), which makes the transformation easy to unit test.
 *
 * <p>Rule for {@code NULL}: a field whose SQL value is {@code NULL} is omitted from the document.
 */
@Component
public class DocumentBuilder {

    private final TypeConverter converter;

    /**
     * Creates the builder.
     *
     * @param converter converts JDBC values to BSON friendly values
     */
    public DocumentBuilder(TypeConverter converter) {
        this.converter = converter;
    }

    /**
     * Builds the document for one root row.
     *
     * @param c      the collection design
     * @param root   the root row
     * @param loaded related rows loaded for the batch the row belongs to
     * @return the document, with {@code _id} taken from the plan's id column
     */
    public Document build(CollectionPlan c, Map<String, Object> root, LoadedBatch loaded) {
        Document doc = new Document();
        doc.put("_id", converter.convert(root.get(c.idFrom().get(0)), null));
        putFields(doc, c.fields(), root);

        for (SnapshotPlan s : c.snapshots()) {
            Map<String, Object> source = loaded.lookup(s.as(), root.get(s.via().fkColumn()));
            if (source != null) {
                doc.put(s.as(), fieldsOf(s.fields(), source));
            }
        }
        for (EmbedPlan e : c.embeds()) {
            List<Document> items = new ArrayList<>();
            for (Map<String, Object> row : loaded.children(e.as(), root.get(e.via().refColumn()))) {
                Document item = fieldsOf(e.fields(), row);
                for (SnapshotPlan s : e.snapshots()) {
                    Map<String, Object> source = loaded.lookup(e.as() + "." + s.as(), row.get(s.via().fkColumn()));
                    if (source != null) {
                        item.put(s.as(), fieldsOf(s.fields(), source));
                    }
                }
                items.add(item);
            }
            if (e.cardinality() == Cardinality.MANY) {
                doc.put(e.as(), items);
            } else if (!items.isEmpty()) {
                doc.put(e.as(), items.get(0));
            }
        }
        return doc;
    }

    private Document fieldsOf(List<FieldMap> fields, Map<String, Object> row) {
        Document d = new Document();
        putFields(d, fields, row);
        return d;
    }

    private void putFields(Document target, List<FieldMap> fields, Map<String, Object> row) {
        for (FieldMap f : fields) {
            Object value = converter.convert(row.get(f.column()), f.type());
            if (value != null) {
                target.put(f.as(), value);
            }
        }
    }
}
