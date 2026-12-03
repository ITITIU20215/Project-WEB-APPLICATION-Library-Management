package com.library.audit.service;

import java.util.Map;

/** Placeholder until F13: accepts every call and writes nothing. Registered by {@link AuditServiceConfig}. */
public class NoOpAuditService implements AuditService {

    @Override
    public void record(String action, String entityType, Long entityId, Map<String, ?> details) {
        // Intentionally empty: F13 replaces this bean with one that writes audit_logs.
    }
}
