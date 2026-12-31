package com.acme.mapper.plan;

/** How many child rows an embedded table contributes to one parent document. */
public enum Cardinality {
    /** At most one child: embedded as a sub-document. */
    ONE,
    /** Many children: embedded as an array of sub-documents. */
    MANY
}
