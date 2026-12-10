package com.library.circulation.dto;

import java.math.BigDecimal;

public record ReturnResponse(LoanResponse loan, FineSummary fine) {

    public ReturnResponse(LoanResponse loan) {
        this(loan, null);
    }

    public record FineSummary(Long id, int daysOverdue, BigDecimal amount) {}
}
