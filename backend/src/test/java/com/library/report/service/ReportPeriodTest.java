package com.library.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.common.ApiException;
import com.library.common.FieldErrorItem;
import com.library.common.ValidationException;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    @Test
    void aMonthIsItsFirstToLastDay() {
        assertThat(ReportPeriod.of("2026-11", null, null, TODAY))
                .isEqualTo(new ReportPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
        assertThat(ReportPeriod.of(" 2028-02 ", null, null, TODAY))
                .isEqualTo(new ReportPeriod(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29)));
    }

    @Test
    void nothingGivenIsThisMonth() {
        assertThat(ReportPeriod.of(null, null, null, TODAY))
                .isEqualTo(new ReportPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
        assertThat(ReportPeriod.of(" ", null, null, TODAY)).isEqualTo(ReportPeriod.of(null, null, null, TODAY));
    }

    @Test
    void fromAndToAreInclusiveUpTo366Days() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        assertThat(ReportPeriod.of(null, from, from, TODAY)).isEqualTo(new ReportPeriod(from, from));
        assertThat(ReportPeriod.of(null, from, from.plusDays(365), TODAY).to()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThatThrownBy(() -> ReportPeriod.of(null, from, from.plusDays(366), TODAY))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo("PERIOD_TOO_LONG");
                    assertThat(e.getParams()).isEqualTo(Map.of("maxDays", 366));
                });
    }

    @Test
    void aBadPeriodIs400() {
        LocalDate day = LocalDate.of(2026, 11, 5);
        assertThat(code(() -> ReportPeriod.of("2026-11", day, null, TODAY))).isEqualTo("INVALID_PERIOD");
        assertThat(code(() -> ReportPeriod.of(null, day, null, TODAY))).isEqualTo("INVALID_PERIOD");
        assertThat(code(() -> ReportPeriod.of(null, null, day, TODAY))).isEqualTo("INVALID_PERIOD");
        assertThat(code(() -> ReportPeriod.of(null, day, day.minusDays(1), TODAY))).isEqualTo("INVALID_DATE_RANGE");
    }

    @Test
    void aMalformedMonthOrAFiveDigitYearIsAFieldError() {
        for (String month : new String[] {"2026-13", "2026-00", "2026-1", "26-11", "2026/11", "0000-01", "abc"}) {
            assertThat(fieldError(() -> ReportPeriod.of(month, null, null, TODAY)))
                    .as(month).isEqualTo(new FieldErrorItem("month", "must be a month (yyyy-MM)"));
        }
        LocalDate far = LocalDate.of(10000, 1, 1);
        assertThat(fieldError(() -> ReportPeriod.of(null, far, far, TODAY)))
                .isEqualTo(new FieldErrorItem("from", "must be a date (yyyy-MM-dd)"));
    }

    private static String code(Runnable call) {
        try {
            call.run();
        } catch (ApiException e) {
            assertThat(e.getStatus().value()).isEqualTo(400);
            return e.getCode();
        }
        throw new AssertionError("no ApiException");
    }

    private static FieldErrorItem fieldError(Runnable call) {
        try {
            call.run();
        } catch (ValidationException e) {
            assertThat(e.getFieldErrors()).hasSize(1);
            return e.getFieldErrors().get(0);
        }
        throw new AssertionError("no ValidationException");
    }
}
