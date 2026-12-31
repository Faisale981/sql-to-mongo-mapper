# SQL-to-MongoDB Data Mapper (Spring Boot)

An AI-assisted service that reads a legacy SQL schema and produces **denormalized MongoDB collections**:
it introspects and profiles the database, asks an LLM to design the document model, validates the design
deterministically, lets a human approve it, then creates the collections, migrates the data and verifies the result.

> **Principle:** the AI proposes, deterministic code verifies, a human approves. The LLM never runs DDL
> and never moves data.

## Pipeline

```
 SQL (read-only)                                                       MongoDB
 ┌──────────┐  1 Introspect   2 Profile    3 Reason (rules + LLM)   4 Generate    5 Migrate    6 Verify
 │ legacy   │ ─▶ tables,keys ─▶ fan-out,  ─▶ MappingPlan (JSON) ─▶ validate ─▶ approve ─▶ collections ─▶ batched ─▶ counts,
 │ database │    indexes       row sizes     + rationale            (PlanValidator) (human)  + validators  upserts    samples
 └──────────┘                                                                                + indexes
```

| Package | Responsibility |
|---|---|
| `introspect` | JDBC metadata reader, foreign key inference for undeclared keys |
| `profile` | Row counts, fan-out, orphan detection, row size estimates, safe SQL identifier quoting |
| `reason` | Rules engine, schema context, prompt, LLM client, plan generator and validator |
| `plan` | The `MappingPlan` records, versioned storage, lifecycle service |
| `generate` | Collections with `$jsonSchema` validators and indexes |
| `migrate` | Keyset-paginated reads, in-memory document assembly, idempotent bulk upserts |
| `verify` | Count, embedded-count, orphan and sampled-document checks |
| `api` | REST controller and error mapping |

## Quick start

Requirements: Java 17+, Maven 3.9+, Docker, an Anthropic API key.

```bash
# 1. Demo infrastructure: PostgreSQL with sample data, and an empty MongoDB
docker compose up -d

# 2. Configuration
export ANTHROPIC_API_KEY=your-key        # the other defaults match docker-compose.yml (see .env.example)

# 3. Run
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC"
```

Then drive the workflow (also available as `requests.http`):

```bash
# Analyse the schema and get an AI-designed plan (status DRAFT)
curl -s -X POST localhost:8080/api/v1/analysis -H 'Content-Type: application/json' \
  -d '{"businessNotes":"The order screen shows the customer name and all lines with product names."}'

ID=<id from the response>
curl -s localhost:8080/api/v1/plans/$ID                              # inspect plan, rationale, validationErrors
curl -s -X POST localhost:8080/api/v1/plans/$ID/submit               # DRAFT -> IN_REVIEW
curl -s -X POST localhost:8080/api/v1/plans/$ID/approve -H 'Content-Type: application/json' \
  -d '{"approver":"jane.architect","comment":"ok"}'                  # -> APPROVED
curl -s -X POST localhost:8080/api/v1/plans/$ID/apply                # creates collections + validators
curl -s -X POST localhost:8080/api/v1/plans/$ID/migrate              # copies data, then builds indexes
curl -s -X POST localhost:8080/api/v1/plans/$ID/verify               # -> VERIFIED if all checks pass
```

Expected result for the sample data: one `orders` collection where each document embeds the order lines
and a snapshot of the customer and product names, so the order screen needs a single read.

## The mapping plan

The plan is the contract between AI, validator, reviewer and code. A join always names the foreign key side
(`fkTable.fkColumn`) and the referenced side (`refTable.refColumn`):

```json
{
  "collections": [{
    "name": "orders", "rootTable": "orders", "idFrom": ["id"],
    "fields":    [{"column": "status", "as": "status", "type": "string", "required": true}],
    "snapshots": [{"as": "customer", "fromTable": "customers",
                   "via": {"fkTable": "orders", "fkColumn": "customer_id", "refTable": "customers", "refColumn": "id"},
                   "fields": [{"column": "id", "as": "id"}, {"column": "name", "as": "name"}]}],
    "embeds":    [{"as": "items", "table": "order_items", "cardinality": "MANY",
                   "via": {"fkTable": "order_items", "fkColumn": "order_id", "refTable": "orders", "refColumn": "id"},
                   "fields": [{"column": "qty", "as": "qty"}], "snapshots": []}],
    "indexes":   [{"keys": [{"field": "customer.id", "direction": 1}], "unique": false}],
    "rationale": "Order screen reads customer and lines together."
  }],
  "unmapped": []
}
```

Dotted names are deliberately avoided as JSON/Mongo map keys (Spring Data rejects them); joins and index keys
are small objects instead.

## What the validator enforces

Valid, unique names; existing tables and columns; every join backed by a declared or inferred foreign key;
measured fan-out within `mapper.limits.max-embedded-array`; estimated document size within `max-doc-bytes`;
every table mapped or listed as unmapped; index keys that exist in the planned document; a single-column `idFrom`.
A plan with errors is stored but **cannot be approved**.

## Configuration (`application.yml`)

| Property | Default | Meaning |
|---|---|---|
| `spring.datasource.*` | local PostgreSQL | The legacy database. Use a read-only account |
| `spring.data.mongodb.uri` | `mongodb://localhost:27017/erp_target` | Target database (also stores `mapping_plans`) |
| `mapper.schema` | `public` | SQL schema to analyse |
| `mapper.llm.model` | `claude-sonnet-5-5` | Model identifier; check the current API docs |
| `mapper.llm.api-key` | `$ANTHROPIC_API_KEY` | Never commit it |
| `mapper.migrate.batch-size` | `2000` | Root rows per batch |
| `mapper.limits.max-embedded-array` | `100` | Largest fan-out allowed for an embedded array |
| `mapper.limits.max-doc-bytes` | `1048576` | Estimated size budget per document |

## Design decisions

- **Keyset pagination** (`WHERE id > ? ORDER BY id` with `maxRows`) instead of one long cursor: portable across
  databases and safe with nested queries.
- **One `IN` query per related table and batch**, grouped in memory: no N+1 queries.
- **Idempotent upserts** (`replaceOne ... upsert`): a migration can be re-run safely.
- **Dead-letter collection** `_migration_errors` for documents the validator rejects; the run continues.
- **Indexes after the load**, which is faster than loading into an indexed collection.
- **`DECIMAL` becomes `Decimal128`**, never `double`. Timestamps are interpreted as UTC (run with `-Duser.timezone=UTC`).
- **NULL rule:** a NULL column is omitted from the document.
- **SQL identifiers** are quoted through `SqlIdentifiers`, which rejects unsafe names.

## Known limitations (sample scope)

- One embedding level (an embedded table may have snapshots but not further embeds).
- Single-column root keys and single-column join keys. Composite keys are skipped or rejected.
- Many-to-many is modelled by embedding the junction table and snapshotting the other side.
- Schema qualification is tested with PostgreSQL semantics; MySQL treats catalogs differently, so adapt `SqlIdentifiers`
  and `SchemaIntrospector` for it.
- No authentication. Add Spring Security with separate analyst, approver and operator roles before real use.
- For large schemas, cluster tables by the foreign key graph and call `PlanGenerator` once per cluster.
- No CDC sync or cutover automation; see the implementation guide (Debezium) for that stage.
- If sample values are ever sent to the LLM, mask PII first (currently only structure and statistics are sent).

## Tests and Javadoc

```bash
mvn test                  # unit tests: rules, validator, generator (fake LLM), converter, builder, schema generator
mvn javadoc:javadoc       # API docs in target/site/apidocs
```

Ideas for next steps: Testcontainers integration test (PostgreSQL + MongoDB) running the full pipeline, a golden set of
schemas for prompt regression tests, a reviewer UI, workload-driven rules via a custom `WorkloadProvider` bean.
