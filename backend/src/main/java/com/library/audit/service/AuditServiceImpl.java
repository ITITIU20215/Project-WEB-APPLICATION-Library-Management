package com.library.audit.service;

import com.library.audit.entity.AuditLog;
import com.library.audit.repository.AuditLogRepository;
import com.library.common.security.CurrentUser;
import com.library.user.repository.UserRepository;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Appends to {@code audit_logs} inside the caller's transaction. */
@Service
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogs;
    private final UserRepository users;
    private final ObjectMapper objectMapper;

    public AuditServiceImpl(AuditLogRepository auditLogs, UserRepository users, ObjectMapper objectMapper) {
        this.auditLogs = auditLogs;
        this.users = users;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String entityType, Long entityId, Map<String, ?> details) {
        AuditLog entry = new AuditLog();
        entry.setAction(Objects.requireNonNull(action, "action"));
        entry.setEntityType(Objects.requireNonNull(entityType, "entityType"));
        entry.setEntityId(entityId);
        entry.setActor(CurrentUser.current().map(user -> users.getReferenceById(user.id())).orElse(null));
        entry.setDetails(details == null ? null : objectMapper.writeValueAsString(details));
        auditLogs.save(entry);
    }
}
