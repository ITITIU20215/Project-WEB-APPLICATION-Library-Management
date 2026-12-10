package com.library.report.service;

import com.library.common.ApiException;
import com.library.common.ValidationException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A report period: library days {@code from} to {@code to}, both inclusive. */
public record ReportPeriod(LocalDate from, LocalDate to) {

    public static final int MAX_DAYS = 366;

    private static final Pattern MONTH = Pattern.compile("(\\d{4})-(0[1-9]|1[0-2])");

    /**
     * {@code month}, or {@code from} + {@code to} (at most {@value #MAX_DAYS} days), never both. Nothing
     * given means the month of {@code today}.
     *
     * @throws ApiException {@code 400 INVALID_PERIOD}, {@code INVALID_DATE_RANGE} or {@code PERIOD_TOO_LONG}
     * @throws ValidationException for a malformed month or a date outside years 1–9999
     */
    public static ReportPeriod of(String month, LocalDate from, LocalDate to, LocalDate today) {
        month = month == null || month.isBlank() ? null : month.trim();
        if (month != null && (from != null || to != null)) {
            throw ApiException.badRequest("INVALID_PERIOD", "Give either month or from and to, not both");
        }
        if (month != null) {
            return ofMonth(parseMonth(month));
        }
        if (from == null && to == null) {
            return ofMonth(YearMonth.from(today));
        }
        if (from == null || to == null) {
            throw ApiException.badRequest("INVALID_PERIOD", "from and to must be given together");
        }
        checkYear("from", from);
        checkYear("to", to);
        if (from.isAfter(to)) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "from must not be after to");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw ApiException.badRequest("PERIOD_TOO_LONG", "The period is longer than " + MAX_DAYS + " days",
                    Map.of("maxDays", MAX_DAYS));
        }
        return new ReportPeriod(from, to);
    }

    /** {@code yyyy-MM}, or a field error on {@code month}. */
    public static YearMonth parseMonth(String month) {
        Matcher m = MONTH.matcher(month == null ? "" : month.trim());
        if (!m.matches() || Integer.parseInt(m.group(1)) < 1) {
            throw ValidationException.of("month", "must be a month (yyyy-MM)");
        }
        return YearMonth.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
    }

    public static ReportPeriod ofMonth(YearMonth month) {
        return new ReportPeriod(month.atDay(1), month.atEndOfMonth());
    }

    // The bounds become UTC timestamps for MySQL DATETIME columns: keep them to four-digit years.
    private static void checkYear(String field, LocalDate date) {
        if (date.getYear() < 1 || date.getYear() > 9999) {
            throw ValidationException.of(field, "must be a date (yyyy-MM-dd)");
        }
    }
}
