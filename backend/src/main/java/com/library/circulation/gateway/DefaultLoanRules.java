package com.library.circulation.gateway;

public class DefaultLoanRules implements LoanRules {

    public static final int DEFAULT_MAX_ACTIVE_LOANS = 5;
    public static final int DEFAULT_LOAN_PERIOD_DAYS = 14;
    public static final int DEFAULT_MAX_RENEWALS = 2;

    @Override
    public int maxActiveLoans() {
        return DEFAULT_MAX_ACTIVE_LOANS;
    }

    @Override
    public int loanPeriodDays() {
        return DEFAULT_LOAN_PERIOD_DAYS;
    }

    @Override
    public int maxRenewals() {
        return DEFAULT_MAX_RENEWALS;
    }
}
