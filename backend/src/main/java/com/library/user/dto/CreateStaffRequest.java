package com.library.user.dto;

import com.library.auth.dto.ProfileRules;
import com.library.common.validation.Password;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/users} (F02 BR-1). {@code role} is a string so that {@code MEMBER} can be
 * refused with its own code ({@code 400 MEMBER_SELF_REGISTER}) and any other value is a field error.
 */
public record CreateStaffRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp = ProfileRules.PHONE_REGEX, message = ProfileRules.PHONE_MESSAGE) String phone,
        @NotNull(message = ROLE_MESSAGE) @Pattern(regexp = "MEMBER|LIBRARIAN|ADMIN", message = ROLE_MESSAGE)
        String role,
        @NotBlank @Password String temporaryPassword) {

    public static final String ROLE_MESSAGE = "must be LIBRARIAN or ADMIN";

    public CreateStaffRequest {
        email = email == null ? null : email.trim();
        phone = ProfileRules.blankToNull(phone);
    }
}
