package com.acme.mapper.migrate;

import java.util.List;
import java.util.Map;

/**
 * The related rows loaded for one batch of root rows. Rows are grouped by normalised key (see
 * {@link KeyNormalizer}) so that documents can be assembled in memory without further queries.
 *
 * @param children embedded child rows: path (the embed name) to parent key to rows
 * @param lookups  snapshot source rows: path to key to row, where the path is {@code snapshot} for a
 *                 root snapshot and {@code embed.snapshot} for a snapshot inside an embed
 */
public record LoadedBatch(Map<String, Map<String, List<Map<String, Object>>>> children,
                          Map<String, Map<String, Map<String, Object>>> lookups) {

    /**
     * Returns the child rows of one parent.
     *
     * @param path      embed name
     * @param parentKey raw value of the parent's referenced key, may be {@code null}
     * @return the rows, possibly empty
     */
    public List<Map<String, Object>> children(String path, Object parentKey) {
        if (parentKey == null) {
            return List.of();
        }
        return children.getOrDefault(path, Map.of()).getOrDefault(KeyNormalizer.norm(parentKey), List.of());
    }

    /**
     * Returns the referenced row for a snapshot.
     *
     * @param path snapshot path
     * @param key  raw foreign key value, may be {@code null}
     * @return the row, or {@code null} if there is none
     */
    public Map<String, Object> lookup(String path, Object key) {
        if (key == null) {
            return null;
        }
        return lookups.getOrDefault(path, Map.of()).get(KeyNormalizer.norm(key));
    }
}
