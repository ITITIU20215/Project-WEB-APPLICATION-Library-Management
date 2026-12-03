package com.library.audit.service;

import java.util.Map;

/**
 * Writes one row to the audit log (F13). Call it from the service method that performs the action. It
 * joins that method's transaction, so a rolled-back action leaves no audit row. Calling it outside a
 * transaction is a bug and throws {@code IllegalTransactionStateException}: put {@code @Transactional} on
 * the calling service.
 *
 * <p>The actor is taken from the security context ({@code null} for scheduled jobs), so callers do not
 * pass it. In tests of your own services, mock this interface.
 */
public interface AuditService {

    /**
     * @param action     what happened, upper snake case, e.g. {@code LOAN_CHECKOUT}, {@code FINE_WAIVED},
     *                   {@code SETTING_CHANGED} (names in {@code docs/features/F13-audit-log.md})
     * @param entityType the kind of record: {@code LOAN}, {@code FINE}, {@code USER}, {@code SETTING},
     *                   {@code COPY}, {@code BOOK} or {@code RESERVATION}
     * @param entityId   the record's id, or {@code null} when it has no numeric id (settings: put the key in
     *                   {@code details})
     * @param details    the facts that matter, stored as JSON, e.g. {@code {"key": "loan.period.days",
     *                   "from": "14", "to": "21"}}; may be {@code null}
     */
    void record(String action, String entityType, Long entityId, Map<String, ?> details);
}
