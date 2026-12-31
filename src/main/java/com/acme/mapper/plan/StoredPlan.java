package com.acme.mapper.plan;

import com.acme.mapper.migrate.MigrationResult;
import com.acme.mapper.verify.VerificationReport;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A versioned mapping plan with its review state, stored in the {@code mapping_plans} collection.
 *
 * @param id                Mongo identifier
 * @param schemaName        analysed SQL schema
 * @param version           1 for the first plan; every edit creates the next version
 * @param status            lifecycle state
 * @param plan              the proposal
 * @param validationErrors  problems found by {@code PlanValidator}; a plan with errors cannot be approved
 * @param createdAt         creation time
 * @param approvedBy        approver, once approved
 * @param approvedAt        approval time
 * @param approvalComment   reviewer comment
 * @param migrationResults  outcome per collection after migration
 * @param verification      verification reports per collection
 */
@Document(collection = "mapping_plans")
public record StoredPlan(@Id String id, String schemaName, int version, PlanStatus status, MappingPlan plan,
                         List<String> validationErrors, Instant createdAt, String approvedBy,
                         Instant approvedAt, String approvalComment, List<MigrationResult> migrationResults,
                         List<VerificationReport> verification) {

    /** Normalises missing lists to empty lists. */
    public StoredPlan {
        validationErrors = validationErrors == null ? List.of() : List.copyOf(validationErrors);
        migrationResults = migrationResults == null ? List.of() : List.copyOf(migrationResults);
        verification = verification == null ? List.of() : List.copyOf(verification);
    }

    /**
     * Returns a copy in another state.
     *
     * @param newStatus the new status
     * @return the updated copy
     */
    public StoredPlan withStatus(PlanStatus newStatus) {
        return new StoredPlan(id, schemaName, version, newStatus, plan, validationErrors, createdAt,
                approvedBy, approvedAt, approvalComment, migrationResults, verification);
    }

    /**
     * Returns an approved copy.
     *
     * @param by      approver name
     * @param comment optional comment
     * @return the updated copy with status {@link PlanStatus#APPROVED}
     */
    public StoredPlan withApproval(String by, String comment) {
        return new StoredPlan(id, schemaName, version, PlanStatus.APPROVED, plan, validationErrors, createdAt,
                by, Instant.now(), comment, migrationResults, verification);
    }

    /**
     * Returns a copy that records migration results.
     *
     * @param results one result per collection
     * @return the updated copy with status {@link PlanStatus#MIGRATED}
     */
    public StoredPlan withMigration(List<MigrationResult> results) {
        return new StoredPlan(id, schemaName, version, PlanStatus.MIGRATED, plan, validationErrors, createdAt,
                approvedBy, approvedAt, approvalComment, results, verification);
    }

    /**
     * Returns a copy that records verification reports.
     *
     * @param reports one report per collection
     * @param passed  whether all checks passed
     * @return the updated copy, {@link PlanStatus#VERIFIED} if passed, otherwise {@link PlanStatus#MIGRATED}
     */
    public StoredPlan withVerification(List<VerificationReport> reports, boolean passed) {
        return new StoredPlan(id, schemaName, version, passed ? PlanStatus.VERIFIED : PlanStatus.MIGRATED, plan,
                validationErrors, createdAt, approvedBy, approvedAt, approvalComment, migrationResults, reports);
    }
}
