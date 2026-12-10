package com.library.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code GET /reports/dashboard} (BR-1): today's figures, {@code date} being today in the library's zone. */
public record DashboardResponse(
        LocalDate date,
        long checkoutsToday,
        long returnsToday,
        long activeLoans,
        long overdueLoans,
        long holdsReady,
        long holdsPending,
        BigDecimal unpaidFines,
        long totalBooks,
        long totalCopies) {}
