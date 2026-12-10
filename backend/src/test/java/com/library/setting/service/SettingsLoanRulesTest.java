package com.library.setting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.library.common.ApiException;
import com.library.setting.SettingKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SettingsLoanRulesTest {

    @Mock private SettingService settings;

    @InjectMocks private SettingsLoanRules rules;

    @Test
    void readsTheThreeLoanRulesFromSettings() {
        when(settings.getInt(SettingKeys.LOAN_PERIOD_DAYS)).thenReturn(21);
        when(settings.getInt(SettingKeys.LOAN_MAX_ACTIVE)).thenReturn(3);
        when(settings.getInt(SettingKeys.LOAN_MAX_RENEWALS)).thenReturn(0);

        assertThat(rules.loanPeriodDays()).isEqualTo(21);
        assertThat(rules.maxActiveLoans()).isEqualTo(3);
        assertThat(rules.maxRenewals()).isZero();
    }

    @Test
    void aMissingRowFallsBackToTheDefault() {
        when(settings.getInt(SettingKeys.LOAN_PERIOD_DAYS))
                .thenThrow(ApiException.notFound("SETTING_NOT_FOUND", "Setting not found: loan.period.days"));

        assertThat(rules.loanPeriodDays()).isEqualTo(14);
    }

    @Test
    void anUnreadableOrOutOfRangeValueFallsBackToTheDefault() {
        when(settings.getInt(SettingKeys.LOAN_MAX_ACTIVE)).thenThrow(new NumberFormatException("abc"));
        when(settings.getInt(SettingKeys.LOAN_MAX_RENEWALS)).thenReturn(-1);
        when(settings.getInt(SettingKeys.LOAN_PERIOD_DAYS)).thenReturn(0);

        assertThat(rules.maxActiveLoans()).isEqualTo(5);
        assertThat(rules.maxRenewals()).isEqualTo(2);
        assertThat(rules.loanPeriodDays()).isEqualTo(14);
    }
}
