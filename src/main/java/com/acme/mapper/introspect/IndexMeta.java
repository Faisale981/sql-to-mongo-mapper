package com.acme.mapper.introspect;

import java.util.List;

/**
 * Description of a SQL index.
 *
 * @param name    index name
 * @param unique  whether the index enforces uniqueness
 * @param columns indexed columns in order
 */
public record IndexMeta(String name, boolean unique, List<String> columns) {
}
