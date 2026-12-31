/**
 * Stage 1 of the pipeline: reads the structure of the legacy SQL schema (tables, columns, keys,
 * indexes) through JDBC metadata and infers undeclared foreign keys.
 */
package com.acme.mapper.introspect;
