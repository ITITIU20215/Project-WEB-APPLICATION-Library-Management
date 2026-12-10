package com.library.setting.service;

import com.library.circulation.gateway.DefaultLoanRules;
import com.library.circulation.gateway.LoanRules;
import com.library.common.ApiException;
import com.library.setting.SettingKeys;
import org.springframework.stereotype.Component;

/**
 * F09's {@link LoanRules} for F06: the loan period, active-loan limit and renewal limit come from the
 * {@code settings} table through {@link SettingService} (cached, evicted when an Admin changes a value), so a
 * change applies to the next checkout or renewal. A missing or unreadable row falls back to the
 * {@link DefaultLoanRules} value rather than failing the checkout.
 */
@Component
public class SettingsLoanRules implements LoanRules {

    private final SettingService settings;

    public SettingsLoanRules(SettingService settings) {
        this.settings = settings;
    }

    @Override
    public int maxActiveLoans() {
        return read(SettingKeys.LOAN_MAX_ACTIVE, DefaultLoanRules.DEFAULT_MAX_ACTIVE_LOANS);
    }

    @Override
    public int loanPeriodDays() {
        return read(SettingKeys.LOAN_PERIOD_DAYS, DefaultLoanRules.DEFAULT_LOAN_PERIOD_DAYS);
    }

    @Override
    public int maxRenewals() {
        return read(SettingKeys.LOAN_MAX_RENEWALS, DefaultLoanRules.DEFAULT_MAX_RENEWALS);
    }

    private int read(SettingKeys key, int fallback) {
        try {
            int value = settings.getInt(key);
            return value >= key.min() && value <= key.max() ? value : fallback;
        } catch (ApiException | NumberFormatException ex) {
            return fallback;
        }
    }
}
