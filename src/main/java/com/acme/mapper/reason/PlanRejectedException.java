package com.acme.mapper.reason;

import java.util.List;

/** Thrown when the AI could not produce a plan that passes validation, even after a retry. */
public class PlanRejectedException extends RuntimeException {

    private final transient List<String> errors;

    /**
     * Creates the exception.
     *
     * @param errors the validation errors of the last attempt
     */
    public PlanRejectedException(List<String> errors) {
        super("The AI could not produce a valid plan: " + errors);
        this.errors = List.copyOf(errors);
    }

    /**
     * Returns the validation errors.
     *
     * @return an immutable list of messages
     */
    public List<String> errors() {
        return errors;
    }
}
