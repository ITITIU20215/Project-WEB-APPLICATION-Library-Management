package com.library.user.dto;

import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import java.time.Instant;
import java.time.ZoneOffset;

/** A user as the API returns it (F01, F02). Never includes the password hash. */
public record UserResponse(
        Long id,
        String email,
        String fullName,
        String phone,
        Role role,
        UserStatus status,
        boolean mustChangePassword,
        Instant createdAt) {

    public static UserResponse from(User user) {
        Instant createdAt = user.getCreatedAt() == null ? null : user.getCreatedAt().toInstant(ZoneOffset.UTC);
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(), user.getRole(),
                user.getStatus(), user.isMustChangePassword(), createdAt);
    }
}
