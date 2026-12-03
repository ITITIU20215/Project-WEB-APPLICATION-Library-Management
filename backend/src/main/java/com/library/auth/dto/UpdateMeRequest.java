package com.library.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of {@code PUT /api/v1/auth/me}. A blank phone becomes null (clears it). */
public record UpdateMeRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp = ProfileRules.PHONE_REGEX, message = ProfileRules.PHONE_MESSAGE) String phone) {

    public UpdateMeRequest {
        phone = ProfileRules.blankToNull(phone);
    }
}
