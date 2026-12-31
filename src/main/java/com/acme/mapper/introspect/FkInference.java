package com.acme.mapper.introspect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Guesses foreign keys that the legacy schema never declared, using the common naming convention
 * {@code <singular>_id -> <singular>s.<pk>}.
 *
 * <p>The results are only <em>candidates</em>. The caller must verify them against the data (see
 * {@code DataProfiler#hasNoOrphans}) before relying on them.
 */
public final class FkInference {

    private FkInference() {
    }

    /**
     * Finds candidate foreign keys.
     *
     * @param tables all introspected tables
     * @return candidate keys, each marked {@code inferred = true}
     */
    public static List<ForeignKeyMeta> infer(List<TableMeta> tables) {
        Map<String, TableMeta> byName = new HashMap<>();
        tables.forEach(t -> byName.put(t.name().toLowerCase(Locale.ROOT), t));

        List<ForeignKeyMeta> result = new ArrayList<>();
        for (TableMeta table : tables) {
            Set<String> declared = new HashSet<>();
            table.foreignKeys().forEach(fk -> fk.childColumns().forEach(c -> declared.add(c.toLowerCase(Locale.ROOT))));
            for (ColumnMeta column : table.columns()) {
                String lower = column.name().toLowerCase(Locale.ROOT);
                if (!lower.endsWith("_id") || lower.length() <= 3 || declared.contains(lower)) {
                    continue;
                }
                String prefix = lower.substring(0, lower.length() - 3);
                for (String candidate : candidateNames(prefix)) {
                    TableMeta target = byName.get(candidate);
                    if (target != null && target != table && target.primaryKey().size() == 1) {
                        result.add(new ForeignKeyMeta("inferred_" + table.name() + "_" + column.name(),
                                table.name(), List.of(column.name()), target.name(),
                                List.of(target.primaryKey().get(0)), true));
                        break;
                    }
                }
            }
        }
        return result;
    }

    private static List<String> candidateNames(String prefix) {
        List<String> names = new ArrayList<>(List.of(prefix, prefix + "s", prefix + "es"));
        if (prefix.endsWith("y")) {
            names.add(prefix.substring(0, prefix.length() - 1) + "ies");
        }
        return names;
    }
}
