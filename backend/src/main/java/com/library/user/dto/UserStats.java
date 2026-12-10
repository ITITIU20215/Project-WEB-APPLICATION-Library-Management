package com.library.user.dto;

import java.math.BigDecimal;

/** A member's counts on the user detail page (F02); worked out by {@code UserStatsQuery}. */
public record UserStats(long activeLoanCount, long pendingReservationCount, BigDecimal outstandingFines) {
}
