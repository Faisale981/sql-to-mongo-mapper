package com.acme.mapper.reason;

/** Minimal abstraction over the language model, so it can be replaced or faked in tests. */
@FunctionalInterface
public interface LlmClient {

    /**
     * Sends one prompt and returns the text of the answer.
     *
     * @param system the system prompt (role, rules, output format)
     * @param user   the user message (the schema context)
     * @return the model's text answer
     * @throws LlmException if the call fails
     */
    String complete(String system, String user);
}
