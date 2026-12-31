package com.acme.mapper.reason;

import com.acme.mapper.plan.Cardinality;
import com.acme.mapper.plan.CollectionPlan;
import com.acme.mapper.plan.EmbedPlan;
import com.acme.mapper.plan.FieldMap;
import com.acme.mapper.plan.IndexKey;
import com.acme.mapper.plan.IndexPlan;
import com.acme.mapper.plan.Join;
import com.acme.mapper.plan.MappingPlan;
import com.acme.mapper.plan.SnapshotPlan;
import com.acme.mapper.plan.Unmapped;
import com.acme.mapper.profile.RelationshipProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic safety net for AI output. The LLM proposes, this class verifies; nothing the model
 * says is trusted. A plan with errors cannot be approved.
 *
 * <p>Checks: names are valid and unique; tables, columns and joins exist and are backed by a
 * foreign key; embedded arrays respect the measured fan-out and size budget; every table is
 * covered; and index keys point at fields that exist in the planned document.
 */
@Component
public class PlanValidator {

    private static final Pattern NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");
    private static final int MAX_INDEXES_PER_COLLECTION = 10;

    /**
     * Validates a plan.
     *
     * @param plan the plan to check
     * @param ctx  the schema context the plan was designed for
     * @return human readable errors; empty if the plan is valid
     */
    public List<String> validate(MappingPlan plan, SchemaContext ctx) {
        List<String> errors = new ArrayList<>();
        if (plan == null || plan.collections().isEmpty()) {
            errors.add("The plan contains no collections");
            return errors;
        }
        Set<String> names = new HashSet<>();
        Set<String> mapped = new HashSet<>();
        for (CollectionPlan c : plan.collections()) {
            validateCollection(c, ctx, names, mapped, errors);
        }
        for (Unmapped u : plan.unmapped()) {
            if (!ctx.hasTable(u.table())) {
                errors.add("Unmapped table does not exist: " + u.table());
            } else {
                mapped.add(lower(u.table()));
            }
        }
        for (String table : ctx.allTables()) {
            if (!mapped.contains(lower(table))) {
                errors.add("Table not mapped: " + table);
            }
        }
        return errors;
    }

    private void validateCollection(CollectionPlan c, SchemaContext ctx, Set<String> names,
                                    Set<String> mapped, List<String> errors) {
        String where = "collection '" + c.name() + "'";
        if (c.name() == null || !NAME.matcher(c.name()).matches() || c.name().toLowerCase(Locale.ROOT).startsWith("system")) {
            errors.add(where + ": invalid collection name");
        } else if (!names.add(lower(c.name()))) {
            errors.add(where + ": duplicate collection name");
        }
        if (!ctx.hasTable(c.rootTable())) {
            errors.add(where + ": unknown root table " + c.rootTable());
            return;
        }
        mapped.add(lower(c.rootTable()));
        if (c.idFrom().size() != 1) {
            errors.add(where + ": idFrom must contain exactly one column");
        } else if (!ctx.hasColumn(c.rootTable(), c.idFrom().get(0))) {
            errors.add(where + ": unknown id column " + c.idFrom().get(0));
        }

        Set<String> used = new HashSet<>();
        Set<String> paths = new HashSet<>();
        paths.add("_id");
        checkFields(where, c.fields(), c.rootTable(), "", used, paths, ctx, errors);
        for (SnapshotPlan s : c.snapshots()) {
            checkSnapshot(where, s, c.rootTable(), "", used, paths, ctx, mapped, errors);
        }
        for (EmbedPlan e : c.embeds()) {
            checkEmbed(where, e, c.rootTable(), used, paths, ctx, mapped, errors);
        }
        checkIndexes(where, c.indexes(), paths, errors);
    }

    private void checkFields(String where, List<FieldMap> fields, String table, String prefix,
                             Set<String> used, Set<String> paths, SchemaContext ctx, List<String> errors) {
        for (FieldMap f : fields) {
            checkName(where, f.as(), used, errors);
            if (!ctx.hasColumn(table, f.column())) {
                errors.add(where + ": unknown column " + table + "." + f.column());
            }
            paths.add(prefix + f.as());
        }
    }

    private void checkSnapshot(String where, SnapshotPlan s, String holderTable, String prefix, Set<String> used,
                               Set<String> paths, SchemaContext ctx, Set<String> mapped, List<String> errors) {
        checkName(where, s.as(), used, errors);
        paths.add(prefix + s.as());
        if (!ctx.hasTable(s.fromTable())) {
            errors.add(where + ": snapshot '" + s.as() + "' uses unknown table " + s.fromTable());
            return;
        }
        mapped.add(lower(s.fromTable()));
        Join j = s.via();
        if (j == null || !same(j.fkTable(), holderTable) || !same(j.refTable(), s.fromTable())) {
            errors.add(where + ": snapshot '" + s.as() + "' needs a join from " + holderTable + " to " + s.fromTable());
        } else {
            checkJoin(where + ": snapshot '" + s.as() + "'", j, ctx, errors);
        }
        checkFields(where, s.fields(), s.fromTable(), prefix + s.as() + ".", new HashSet<>(), paths, ctx, errors);
    }

    private void checkEmbed(String where, EmbedPlan e, String rootTable, Set<String> used, Set<String> paths,
                            SchemaContext ctx, Set<String> mapped, List<String> errors) {
        checkName(where, e.as(), used, errors);
        paths.add(e.as());
        if (!ctx.hasTable(e.table())) {
            errors.add(where + ": embed '" + e.as() + "' uses unknown table " + e.table());
            return;
        }
        mapped.add(lower(e.table()));
        if (e.cardinality() == null) {
            errors.add(where + ": embed '" + e.as() + "' has no cardinality");
        }
        Join j = e.via();
        if (j == null || !same(j.fkTable(), e.table()) || !same(j.refTable(), rootTable)) {
            errors.add(where + ": embed '" + e.as() + "' needs a join from " + e.table() + " to " + rootTable);
        } else {
            Optional<RelationshipProfile> rel = checkJoin(where + ": embed '" + e.as() + "'", j, ctx, errors);
            rel.ifPresent(r -> checkFanout(where, e, r, ctx, errors));
        }
        String prefix = e.as() + ".";
        checkFields(where, e.fields(), e.table(), prefix, new HashSet<>(), paths, ctx, errors);
        Set<String> innerUsed = new HashSet<>();
        e.fields().forEach(f -> innerUsed.add(f.as()));
        for (SnapshotPlan s : e.snapshots()) {
            checkSnapshot(where, s, e.table(), prefix, innerUsed, paths, ctx, mapped, errors);
        }
    }

    private void checkFanout(String where, EmbedPlan e, RelationshipProfile rel, SchemaContext ctx, List<String> errors) {
        if (e.cardinality() == Cardinality.MANY) {
            if (rel.maxFanout() > ctx.limits().maxEmbeddedArray()) {
                errors.add(where + ": embed '" + e.as() + "' has max fan-out " + rel.maxFanout()
                        + ", above the limit of " + ctx.limits().maxEmbeddedArray());
            }
            double estimated = ctx.avgRowBytes(e.table()) * rel.maxFanout();
            if (estimated > ctx.limits().maxDocBytes()) {
                errors.add(where + ": embed '" + e.as() + "' may reach about " + (long) estimated
                        + " bytes, above the document budget");
            }
        } else if (e.cardinality() == Cardinality.ONE && rel.maxFanout() > 1) {
            errors.add(where + ": embed '" + e.as() + "' is declared ONE but the measured fan-out is " + rel.maxFanout());
        }
    }

    private Optional<RelationshipProfile> checkJoin(String where, Join j, SchemaContext ctx, List<String> errors) {
        if (!ctx.hasColumn(j.fkTable(), j.fkColumn()) || !ctx.hasColumn(j.refTable(), j.refColumn())) {
            errors.add(where + ": join uses unknown columns");
            return Optional.empty();
        }
        Optional<RelationshipProfile> rel = ctx.relationship(j.fkTable(), j.fkColumn(), j.refTable());
        if (rel.isEmpty()) {
            errors.add(where + ": join " + j.fkTable() + "." + j.fkColumn() + " -> " + j.refTable()
                    + " is not backed by a declared or inferred foreign key");
        }
        return rel;
    }

    private void checkIndexes(String where, List<IndexPlan> indexes, Set<String> paths, List<String> errors) {
        if (indexes.size() > MAX_INDEXES_PER_COLLECTION) {
            errors.add(where + ": more than " + MAX_INDEXES_PER_COLLECTION + " indexes");
        }
        for (IndexPlan index : indexes) {
            if (index.keys().isEmpty()) {
                errors.add(where + ": index without keys");
            }
            for (IndexKey key : index.keys()) {
                if (key.direction() != 1 && key.direction() != -1) {
                    errors.add(where + ": index direction must be 1 or -1 for " + key.field());
                }
                if (key.field() == null || !paths.contains(key.field())) {
                    errors.add(where + ": index key '" + key.field() + "' is not a field of the planned document");
                }
            }
        }
    }

    private void checkName(String where, String name, Set<String> used, List<String> errors) {
        if (name == null || !NAME.matcher(name).matches() || "_id".equals(name)) {
            errors.add(where + ": invalid field name '" + name + "'");
        } else if (!used.add(name)) {
            errors.add(where + ": duplicate field name '" + name + "'");
        }
    }

    private static boolean same(String a, String b) {
        return a != null && a.equalsIgnoreCase(b);
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
