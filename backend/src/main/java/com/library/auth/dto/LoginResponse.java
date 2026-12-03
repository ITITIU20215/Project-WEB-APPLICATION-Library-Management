package com.library.auth.dto;

import com.library.user.dto.UserResponse;

/** Response of {@code POST /api/v1/auth/login}. {@code expiresIn} is in seconds. */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static final String BEARER = "Bearer";
}
