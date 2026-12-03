package com.library.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/v1/auth/login}. Email is trimmed. */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {

    public LoginRequest {
        email = email == null ? null : email.trim();
    }
}
