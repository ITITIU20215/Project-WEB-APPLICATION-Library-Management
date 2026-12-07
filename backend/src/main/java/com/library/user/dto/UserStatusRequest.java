package com.library.user.dto;

/** Body of {@code PATCH /api/v1/users/{id}/status}. The service turns an unknown status into a field error. */
public record UserStatusRequest(String status) {
}
