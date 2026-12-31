package com.acme.mapper.reason;

/** Thrown when a call to the LLM fails or returns an unusable response. */
public class LlmException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message what went wrong
     */
    public LlmException(String message) {
        super(message);
    }

    /**
     * Creates the exception with a cause.
     *
     * @param message what went wrong
     * @param cause   the underlying error
     */
    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
