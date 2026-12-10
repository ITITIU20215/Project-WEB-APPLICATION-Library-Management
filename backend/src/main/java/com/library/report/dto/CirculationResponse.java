package com.library.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** {@code GET /reports/circulation} (BR-2): one row per day of {@code month} ({@code yyyy-MM}), zeros included. */
public record CirculationResponse(String month, List<Day> days, Totals totals) {

    public record Day(LocalDate date, long checkouts, long returns) {}

    /** {@code renewals} counts renewals of the loans checked out in the month, an approximation. */
    public record Totals(
            long checkouts,
            long returns,
            long renewals,
            long borrowers,
            BigDecimal finesCreated,
            BigDecimal finesCollected) {}
}
