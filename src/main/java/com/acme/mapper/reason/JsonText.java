package com.acme.mapper.reason;

/** Small helpers for cleaning up LLM output. */
public final class JsonText {

    private JsonText() {
    }

    /**
     * Extracts the outermost JSON object from text that may contain markdown fences or commentary.
     *
     * @param raw the raw model output
     * @return the substring from the first {@code '{'} to the last {@code '}'}
     * @throws IllegalArgumentException if the text contains no JSON object
     */
    public static String extractObject(String raw) {
        int start = raw == null ? -1 : raw.indexOf('{');
        int end = raw == null ? -1 : raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("No JSON object found in the model response");
        }
        return raw.substring(start, end + 1);
    }
}
