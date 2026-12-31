package com.acme.mapper.verify;

import java.util.List;
import java.util.Map;

/**
 * Result of the checks for one collection.
 *
 * @param collection       collection name
 * @param sqlRootCount     rows in the SQL root table
 * @param mongoRootCount   documents in the collection
 * @param embeddedDelta    per embed: actual embedded elements minus expected elements (0 is correct)
 * @param orphanChildRows  per embed: child rows whose parent does not exist and were therefore dropped
 * @param sampleChecked    documents compared field by field against a fresh rebuild from SQL
 * @param sampleMismatches documents that differ from the rebuild
 * @param issues           human readable problems; empty if everything matches
 * @param passed           {@code true} if there are no issues
 */
public record VerificationReport(String collection, long sqlRootCount, long mongoRootCount,
                                 Map<String, Long> embeddedDelta, Map<String, Long> orphanChildRows,
                                 long sampleChecked, long sampleMismatches, List<String> issues,
                                 boolean passed) {
}
