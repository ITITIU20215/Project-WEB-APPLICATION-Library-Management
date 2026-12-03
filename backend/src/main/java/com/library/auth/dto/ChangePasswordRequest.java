package com.library.auth.dto;

import com.library.common.validation.Password;
import jakarta.validation.constraints.NotBlank;

/** Body of {@code PUT /api/v1/auth/me/password}. */
public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Password String newPassword) {
}
