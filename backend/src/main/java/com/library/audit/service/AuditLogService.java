package com.library.audit.service;

import com.library.audit.dto.AuditLogFilter;
import com.library.audit.dto.AuditLogResponse;
import com.library.audit.entity.AuditLog;
import com.library.audit.repository.AuditLogRepository;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Reads the audit log (F13). There is deliberately no update or delete. */
@Service
@Transactional(readOnly = true)
public class AuditLogService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final AuditLogRepository auditLogs;
    private final LibraryTime time;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository auditLogs, LibraryTime time, ObjectMapper objectMapper) {
        this.auditLogs = auditLogs;
        this.time = time;
        this.objectMapper = objectMapper;
    }

    /** Entries matching every given filter, newest first; the request's own sort is ignored. */
    public PageResponse<AuditLogResponse> search(AuditLogFilter filter, Pageable pageable) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "from must not be after to");
        }
        Pageable page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
        return PageResponse.from(auditLogs.findAll(matching(filter), page)
                .map(entry -> AuditLogResponse.from(entry, details(entry))));
    }

    private Specification<AuditLog> matching(AuditLogFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (filter.actorId() != null) {
                where.add(cb.equal(root.get("actor").get("id"), filter.actorId()));
            }
            if (filter.action() != null) {
                where.add(cb.equal(root.get("action"), filter.action()));
            }
            if (filter.entityType() != null) {
                where.add(cb.equal(root.get("entityType"), filter.entityType()));
            }
            if (filter.entityId() != null) {
                where.add(cb.equal(root.get("entityId"), filter.entityId()));
            }
            // created_at is UTC; the days are the library's, so compare with the UTC start of each day.
            if (filter.from() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), time.startOfDayUtc(filter.from())));
            }
            if (filter.to() != null) {
                where.add(cb.lessThan(root.get("createdAt"), time.startOfDayUtc(filter.to().plusDays(1))));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private JsonNode details(AuditLog entry) {
        return entry.getDetails() == null ? null : objectMapper.readTree(entry.getDetails());
    }
}
