package com.library.circulation.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class LoanTest {

    private static final LocalDate DUE = LocalDate.of(2026, 12, 10);

    private Loan loan(LoanStatus status, LocalDateTime returnedAt) {
        Loan loan = new Loan();
        loan.setDueDate(DUE);
        loan.setStatus(status);
        loan.setReturnedAt(returnedAt);
        return loan;
    }

    @Test
    void daysOverdue_activeLoanCountsUpToToday() {
        assertThat(loan(LoanStatus.ACTIVE, null).daysOverdue(LocalDate.of(2026, 12, 26)))
                .isEqualTo(16);
    }

    @Test
    void daysOverdue_zeroWhenNotYetDue() {
        assertThat(loan(LoanStatus.ACTIVE, null).daysOverdue(DUE)).isZero();
        assertThat(loan(LoanStatus.ACTIVE, null).daysOverdue(DUE.minusDays(3))).isZero();
    }

    @Test
    void daysOverdue_returnedLoanCountsUpToReturnDay() {
        Loan returned = loan(LoanStatus.RETURNED, LocalDateTime.of(2026, 12, 13, 9, 30));
        assertThat(returned.daysOverdue(LocalDate.of(2027, 1, 20))).isEqualTo(3);
    }
}
