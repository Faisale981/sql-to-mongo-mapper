package com.acme.mapper.reason;

/** The vocabulary of modelling patterns shared by the rules engine, the prompt and the reviewer. */
public enum EmbeddingPattern {
    /** One-to-one child: embed as a sub-document. */
    EMBED_ONE,
    /** Bounded one-to-many child that is read with its parent: embed as an array. */
    EMBED_ARRAY,
    /** Unbounded or fast-growing child: keep in its own collection and reference the parent. */
    REFERENCE,
    /** Copy a few read-mostly fields of a referenced row into the document. */
    SNAPSHOT,
    /** No rule applies; the AI and the reviewer decide. */
    AI_DECIDES
}
