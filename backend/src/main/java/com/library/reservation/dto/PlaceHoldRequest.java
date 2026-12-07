package com.library.reservation.dto;

import jakarta.validation.constraints.NotNull;

public record PlaceHoldRequest(@NotNull Long bookId, Long memberId) {}
