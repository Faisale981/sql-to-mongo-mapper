/**
 * Stage 5 of the pipeline: streams rows from SQL in key order, assembles denormalized documents
 * and writes them to MongoDB with idempotent bulk upserts.
 */
package com.acme.mapper.migrate;
