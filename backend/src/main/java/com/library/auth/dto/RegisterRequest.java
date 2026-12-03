package com.library.auth.dto;

import com.library.common.validation.Password;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/auth/register}. Email is trimmed and a blank phone becomes null. */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Password String password,
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp = ProfileRules.PHONE_REGEX, message = ProfileRules.PHONE_MESSAGE) String phone) {

    public RegisterRequest {
        email = email == null ? null : email.trim();
        phone = ProfileRules.blankToNull(phone);
    }
}
