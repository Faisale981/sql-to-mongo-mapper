package com.acme.mapper.plan;

import com.acme.mapper.config.MapperProperties;
import com.acme.mapper.generate.CollectionGenerator;
import com.acme.mapper.migrate.MigrationResult;
import com.acme.mapper.migrate.MigrationService;
import com.acme.mapper.reason.PlanGenerator;
import com.acme.mapper.reason.PlanNormalizer;
import com.acme.mapper.reason.PlanValidator;
import com.acme.mapper.reason.SchemaContext;
import com.acme.mapper.verify.VerificationReport;
import com.acme.mapper.verify.VerificationService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Orchestrates the plan lifecycle:
 * {@code DRAFT -> IN_REVIEW -> APPROVED -> APPLIED -> MIGRATED -> VERIFIED}.
 *
 * <p>Each transition checks the current state, so for example data can never be migrated from a
 * plan that nobody approved.
 */
@Service
public class PlanService {

    private final AnalysisService analysis;
    private final PlanGenerator generator;
    private final PlanValidator validator;
    private final PlanRepository repository;
    private final CollectionGenerator collections;
    private final MigrationService migration;
    private final VerificationService verification;
    private final MapperProperties properties;

    /**
     * Creates the service.
     *
     * @param analysis     builds the schema context
     * @param generator    asks the AI for a plan
     * @param validator    validates plans
     * @param repository   stores plans
     * @param collections  creates collections and indexes
     * @param migration    copies the data
     * @param verification checks the result
     * @param properties   application settings
     */
    public PlanService(AnalysisService analysis, PlanGenerator generator, PlanValidator validator,
                       PlanRepository repository, CollectionGenerator collections, MigrationService migration,
                       VerificationService verification, MapperProperties properties) {
        this.analysis = analysis;
        this.generator = generator;
        this.validator = validator;
        this.repository = repository;
        this.collections = collections;
        this.migration = migration;
        this.verification = verification;
        this.properties = properties;
    }

    /**
     * Analyses the schema, asks the AI for a plan and stores it as a new draft.
     *
     * @param notes optional business context for the AI
     * @return the stored draft
     */
    public StoredPlan analyze(String notes) {
        SchemaContext ctx = analysis.buildContext(notes);
        MappingPlan plan = generator.generate(ctx);
        return repository.save(newVersion(properties.schema(), plan, List.of()));
    }

    /**
     * Returns a plan by id.
     *
     * @param id plan id
     * @return the stored plan
     * @throws PlanNotFoundException if it does not exist
     */
    public StoredPlan get(String id) {
        return repository.findById(id).orElseThrow(() -> new PlanNotFoundException(id));
    }

    /**
     * Lists all versions of the plans for the configured schema, newest first.
     *
     * @return stored plans
     */
    public List<StoredPlan> list() {
        return repository.findBySchemaNameOrderByVersionDesc(properties.schema());
    }

    /**
     * Stores a reviewer's edit as a new version. The edited plan is validated again; errors are
     * stored with it and block approval.
     *
     * @param id      the plan being edited
     * @param edited  the edited plan
     * @return the new draft version
     */
    public StoredPlan update(String id, MappingPlan edited) {
        StoredPlan old = get(id);
        SchemaContext ctx = analysis.buildContext(null);
        MappingPlan normalized = PlanNormalizer.fillTypes(edited, ctx);
        return repository.save(newVersion(old.schemaName(), normalized, validator.validate(normalized, ctx)));
    }

    /**
     * Moves a draft to review.
     *
     * @param id plan id
     * @return the updated plan
     */
    public StoredPlan submit(String id) {
        StoredPlan p = require(id, PlanStatus.DRAFT);
        return repository.save(p.withStatus(PlanStatus.IN_REVIEW));
    }

    /**
     * Approves a plan. The approver is recorded for the audit trail.
     *
     * @param id       plan id
     * @param approver name of the approving person
     * @param comment  optional comment
     * @return the approved plan
     * @throws IllegalStateException if the plan has validation errors or is in the wrong state
     */
    public StoredPlan approve(String id, String approver, String comment) {
        StoredPlan p = require(id, PlanStatus.DRAFT, PlanStatus.IN_REVIEW);
        if (!p.validationErrors().isEmpty()) {
            throw new IllegalStateException("The plan has validation errors and cannot be approved: " + p.validationErrors());
        }
        return repository.save(p.withApproval(approver, comment));
    }

    /**
     * Creates the collections and validators in MongoDB.
     *
     * @param id plan id (must be approved)
     * @return the updated plan
     */
    public StoredPlan apply(String id) {
        StoredPlan p = require(id, PlanStatus.APPROVED);
        collections.applyAll(p.plan());
        return repository.save(p.withStatus(PlanStatus.APPLIED));
    }

    /**
     * Copies the data and creates the indexes.
     *
     * @param id plan id (collections must be applied)
     * @return the updated plan with migration results
     */
    public StoredPlan migrate(String id) {
        StoredPlan p = require(id, PlanStatus.APPLIED);
        List<MigrationResult> results = new ArrayList<>();
        p.plan().collections().forEach(c -> results.add(migration.migrate(c)));
        collections.createIndexes(p.plan());
        return repository.save(p.withMigration(results));
    }

    /**
     * Verifies the migrated data and records the reports.
     *
     * @param id plan id (must be migrated)
     * @return the updated plan, {@link PlanStatus#VERIFIED} if all checks passed
     */
    public StoredPlan verify(String id) {
        StoredPlan p = require(id, PlanStatus.MIGRATED, PlanStatus.VERIFIED);
        List<VerificationReport> reports = p.plan().collections().stream().map(verification::verify).toList();
        boolean passed = reports.stream().allMatch(VerificationReport::passed);
        return repository.save(p.withVerification(reports, passed));
    }

    private StoredPlan newVersion(String schema, MappingPlan plan, List<String> errors) {
        int next = repository.findBySchemaNameOrderByVersionDesc(schema).stream()
                .findFirst().map(s -> s.version() + 1).orElse(1);
        return new StoredPlan(null, schema, next, PlanStatus.DRAFT, plan, errors, Instant.now(),
                null, null, null, List.of(), List.of());
    }

    private StoredPlan require(String id, PlanStatus... allowed) {
        StoredPlan p = get(id);
        if (!Arrays.asList(allowed).contains(p.status())) {
            throw new IllegalStateException("Plan " + id + " is " + p.status() + "; expected one of "
                    + Arrays.toString(allowed));
        }
        return p;
    }
}
