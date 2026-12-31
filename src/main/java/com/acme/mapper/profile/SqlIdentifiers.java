package com.acme.mapper.profile;

import com.acme.mapper.config.MapperProperties;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Safely quotes SQL identifiers (table and column names).
 *
 * <p>Identifiers cannot be passed as bind parameters, so every dynamic statement in this
 * application builds its identifiers through this class. It uses the quote string reported by the
 * database and rejects names that contain the quote character or control characters, which
 * prevents SQL injection through names.
 */
@Component
public class SqlIdentifiers {

    private final DataSource dataSource;
    private final String schema;
    private volatile String quote;

    /**
     * Creates the component for Spring.
     *
     * @param dataSource the legacy database
     * @param properties application settings (provides the schema)
     */
    @Autowired
    public SqlIdentifiers(DataSource dataSource, MapperProperties properties) {
        this.dataSource = dataSource;
        this.schema = properties.schema();
    }

    /**
     * Creates an instance with a fixed quote string; intended for tests.
     *
     * @param quote  quote string, for example {@code "}
     * @param schema schema to prefix, or {@code null} for none
     */
    public SqlIdentifiers(String quote, String schema) {
        this.dataSource = null;
        this.quote = quote;
        this.schema = schema;
    }

    /**
     * Quotes a single identifier.
     *
     * @param identifier the raw name
     * @return the quoted name
     * @throws IllegalArgumentException if the name is blank or contains the quote or control characters
     */
    public String quote(String identifier) {
        String q = quoteString();
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Blank SQL identifier");
        }
        if (identifier.contains(q) || identifier.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Unsafe SQL identifier: " + identifier);
        }
        return q + identifier + q;
    }

    /**
     * Returns the quoted, schema-qualified table name.
     *
     * @param table the raw table name
     * @return for example {@code "public"."orders"}
     */
    public String table(String table) {
        return (schema == null || schema.isBlank() ? "" : quote(schema) + ".") + quote(table);
    }

    private String quoteString() {
        String q = quote;
        if (q == null) {
            q = detect();
            quote = q;
        }
        return q;
    }

    private String detect() {
        try (Connection c = dataSource.getConnection()) {
            String s = c.getMetaData().getIdentifierQuoteString();
            return s == null || s.isBlank() ? "\"" : s.trim();
        } catch (SQLException e) {
            return "\"";
        }
    }
}
