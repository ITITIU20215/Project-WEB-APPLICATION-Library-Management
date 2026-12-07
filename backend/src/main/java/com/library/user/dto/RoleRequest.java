package com.library.user.dto;

/** Body of {@code PATCH /api/v1/users/{id}/role}. The service turns an unknown role into a field error. */
public record RoleRequest(String role) {
}
