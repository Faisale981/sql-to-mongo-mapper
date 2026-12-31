package com.acme.mapper.plan;

/** Lifecycle of a stored plan. Only forward transitions are allowed, except edits that create a new version. */
public enum PlanStatus {
    /** Generated or edited; not yet reviewed. */
    DRAFT,
    /** Submitted to a reviewer. */
    IN_REVIEW,
    /** Approved by a named person; may be applied. */
    APPROVED,
    /** Collections and validators exist in MongoDB. */
    APPLIED,
    /** Data has been copied and indexes created. */
    MIGRATED,
    /** All verification checks passed. */
    VERIFIED
}
