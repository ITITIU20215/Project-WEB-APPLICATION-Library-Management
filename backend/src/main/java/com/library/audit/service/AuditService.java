package com.library.audit.service;

import java.util.Map;

/**
 * Writes one row to the audit log (F13). Call it from the service method that performs the action, inside
 * the same transaction, so a rolled-back action leaves no audit row.
 *
 * <p>Until F13 ships, {@link NoOpAuditService} is used and nothing is written; call sites stay the same
 * when the real implementation replaces it. The actor is taken from the security context (null for
 * scheduled jobs), so callers do not pass it.
 */
public interface AuditService {

    /**
     * @param action     what happened, upper snake case, e.g. {@code LOAN_CHECKOUT}, {@code FINE_WAIVED},
     *                   {@code SETTING_CHANGED} (names in {@code docs/features/F13-audit-log.md})
     * @param entityType the kind of record, e.g. {@code LOAN}, {@code BOOK_COPY}, {@code SETTING}
     * @param entityId   the record's id, or {@code null} when it has no numeric id (settings: put the key in
     *                   {@code details})
     * @param details    extra facts stored as JSON, e.g. {@code {"key": "loan.period.days", "from": 14,
     *                   "to": 21}}; may be {@code null}
     */
    void record(String action, String entityType, Long entityId, Map<String, ?> details);
}
