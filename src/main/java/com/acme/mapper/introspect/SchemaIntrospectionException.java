package com.acme.mapper.introspect;

/** Thrown when the SQL metadata cannot be read. */
public class SchemaIntrospectionException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message what failed
     * @param cause   the underlying {@link java.sql.SQLException}
     */
    public SchemaIntrospectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
