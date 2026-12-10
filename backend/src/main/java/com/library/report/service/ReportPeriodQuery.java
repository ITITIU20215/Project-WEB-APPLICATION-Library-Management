package com.library.report.service;

import java.time.LocalDate;

/** The period parameters as the request gave them: {@code month}, or {@code from} + {@code to}. */
public record ReportPeriodQuery(String month, LocalDate from, LocalDate to) {

    /** The checked period; see {@link ReportPeriod#of}. */
    public ReportPeriod resolve(LocalDate today) {
        return ReportPeriod.of(month, from, to, today);
    }
}
