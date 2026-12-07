package com.library.circulation.dto;

import jakarta.validation.constraints.NotBlank;

public record ReturnRequest(@NotBlank(message = "barcode is required") String barcode) {}
