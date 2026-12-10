package com.library.circulation.gateway;

/**
 * Circulation policy parameters (F06). F09 (Settings) provides a bean backed by {@code settings};
 * until then {@link DefaultLoanRules} supplies the standard defaults.
 */
public interface LoanRules {

    int maxActiveLoans();

    int loanPeriodDays();

    int maxRenewals();
}
