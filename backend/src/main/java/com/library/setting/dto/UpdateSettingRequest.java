package com.library.setting.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code PUT /settings/{key}} (F09). The value is a string for every type; the service parses it. */
public record UpdateSettingRequest(@NotBlank String value) {
}
