package com.acme.mapper.profile;

/**
 * Measured statistics of one foreign key relationship.
 *
 * @param parentTable referenced table
 * @param childTable  table that holds the foreign key
 * @param fkColumn    foreign key column in the child table
 * @param parentRows  number of rows in the parent table
 * @param childRows   number of rows in the child table
 * @param avgFanout   average number of children per parent ({@code childRows / parentRows})
 * @param maxFanout   largest number of children of any single parent
 * @param inferred    {@code true} if the relationship was inferred and not declared
 */
public record RelationshipProfile(String parentTable, String childTable, String fkColumn,
                                  long parentRows, long childRows, double avgFanout,
                                  long maxFanout, boolean inferred) {
}
