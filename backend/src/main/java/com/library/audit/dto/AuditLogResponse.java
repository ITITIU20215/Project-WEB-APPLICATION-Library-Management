package com.library.audit.dto;

import com.library.audit.entity.AuditLog;
import com.library.user.entity.User;
import java.time.Instant;
import java.time.ZoneOffset;
import tools.jackson.databind.JsonNode;

/** One audit entry. {@code details} is the stored JSON as an object; {@code actor} is null for the system. */
public record AuditLogResponse(
        Long id,
        String action,
        String entityType,
        Long entityId,
        JsonNode details,
        Instant createdAt,
        Actor actor) {

    public record Actor(Long id, String fullName) {}

    public static AuditLogResponse from(AuditLog entry, JsonNode details) {
        User actor = entry.getActor();
        return new AuditLogResponse(
                entry.getId(),
                entry.getAction(),
                entry.getEntityType(),
                entry.getEntityId(),
                details,
                entry.getCreatedAt().toInstant(ZoneOffset.UTC),
                actor == null ? null : new Actor(actor.getId(), actor.getFullName()));
    }
}
