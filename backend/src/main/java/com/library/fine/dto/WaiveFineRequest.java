package com.library.fine.dto;

import jakarta.validation.constraints.NotBlank;

public record WaiveFineRequest(@NotBlank String reason) {}
