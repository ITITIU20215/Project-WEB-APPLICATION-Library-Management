package com.library.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A row of {@code GET /reports/overdue} (BR-3). {@code estimatedFine} is days overdue × {@code fine.per.day}. */
public record OverdueRow(
        Long loanId,
        Member member,
        ReportBook book,
        String barcode,
        LocalDate dueDate,
        long daysOverdue,
        BigDecimal estimatedFine) {

    /** With the contact details staff need to call the member. */
    public record Member(Long id, String fullName, String email, String phone) {}
}
