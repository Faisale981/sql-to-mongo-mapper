package com.acme.mapper.plan;

/** Thrown when a plan id does not exist. */
public class PlanNotFoundException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param id the unknown plan id
     */
    public PlanNotFoundException(String id) {
        super("Plan not found: " + id);
    }
}
