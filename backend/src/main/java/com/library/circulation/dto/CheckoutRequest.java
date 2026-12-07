package com.library.circulation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(
        @NotNull(message = "memberId is required") Long memberId,
        @NotBlank(message = "barcode is required") String barcode) {}
