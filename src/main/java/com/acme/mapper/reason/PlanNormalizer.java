package com.acme.mapper.reason;

import com.acme.mapper.introspect.ColumnMeta;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.FieldMap;
import com.acme.mapper.plan.LogicalTypes;
import com.acme.mapper.plan.MappingPlan;
import com.acme.mapper.plan.SnapshotPlan;
import java.util.List;
import java.util.Optional;

/**
 * Completes a plan with facts the AI should not have to guess: missing logical types are derived
 * from the column type, and NOT NULL columns become {@code required}.
 */
public final class PlanNormalizer {

    private PlanNormalizer() {
    }

    /**
     * Fills missing types and required flags.
     *
     * @param plan the plan as proposed
     * @param ctx  the schema context
     * @return a new, completed plan
     */
    public static MappingPlan fillTypes(MappingPlan plan, SchemaContext ctx) {
        List<CollectionPlan> collections = plan.collections().stream().map(c -> new CollectionPlan(
                c.name(), c.rootTable(), c.idFrom(), fill(c.fields(), c.rootTable(), ctx),
                c.snapshots().stream().map(s -> snapshot(s, ctx)).toList(),
                c.embeds().stream().map(e -> new EmbedPlan(e.as(), e.table(), e.cardinality(), e.via(),
                        fill(e.fields(), e.table(), ctx),
                        e.snapshots().stream().map(s -> snapshot(s, ctx)).toList())).toList(),
                c.indexes(), c.rationale())).toList();
        return new MappingPlan(collections, plan.unmapped());
    }

    private static SnapshotPlan snapshot(SnapshotPlan s, SchemaContext ctx) {
        return new SnapshotPlan(s.as(), s.fromTable(), s.via(), fill(s.fields(), s.fromTable(), ctx));
    }

    private static List<FieldMap> fill(List<FieldMap> fields, String table, SchemaContext ctx) {
        return fields.stream().map(f -> {
            Optional<ColumnMeta> column = ctx.table(table).flatMap(t -> t.columns().stream()
                    .filter(c -> c.name().equalsIgnoreCase(f.column())).findFirst());
            if (column.isEmpty()) {
                return f;
            }
            String type = f.type() == null || f.type().isBlank() ? LogicalTypes.fromJdbc(column.get().jdbcType()) : f.type();
            return new FieldMap(f.column(), f.as(), type, f.required() || !column.get().nullable());
        }).toList();
    }
}
