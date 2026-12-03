package com.library.audit.dto;

import java.time.LocalDate;

/**
 * Filters for {@code GET /audit-logs}; every field is optional. {@code from} and {@code to} are days in the
 * library's time zone, both inclusive.
 */
public record AuditLogFilter(
        Long actorId,
        String action,
        String entityType,
        Long entityId,
        LocalDate from,
        LocalDate to) {

    public AuditLogFilter {
        action = blankToNull(action);
        entityType = blankToNull(entityType);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
