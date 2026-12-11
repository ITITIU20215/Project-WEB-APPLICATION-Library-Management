package com.library.circulation.gateway;

/**
 * Circulation policy parameters (F06). F09's {@code SettingsLoanRules} reads them from {@code settings};
 * {@link DefaultLoanRules} supplies the standard defaults when no such bean is present (e.g. in slice tests).
 */
public interface LoanRules {

    int maxActiveLoans();

    int loanPeriodDays();

    int maxRenewals();
}
