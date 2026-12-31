package com.acme.mapper.plan;

/**
 * Maps one SQL column to one document field.
 *
 * @param column   source column name
 * @param as       target field name ({@code column} is used if blank)
 * @param type     logical type: string, int, long, decimal, double, bool, date or binary
 *                 (see {@link LogicalTypes}); filled from the column type if missing
 * @param required {@code true} if the field must be present (set for NOT NULL columns)
 */
public record FieldMap(String column, String as, String type, boolean required) {

    /** Defaults the target name to the column name. */
    public FieldMap {
        if (as == null || as.isBlank()) {
            as = column;
        }
    }
}
