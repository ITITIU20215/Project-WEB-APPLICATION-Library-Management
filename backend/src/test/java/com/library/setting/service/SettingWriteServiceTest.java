package com.library.setting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.common.FieldErrorItem;
import com.library.common.ValidationException;
import com.library.setting.SettingKeys;
import org.junit.jupiter.api.Test;

/** F09 BR-3: how a value is parsed and checked against its key's type and range. */
class SettingWriteServiceTest {

    @Test
    void valuesAreStoredWithoutTrailingZeros() {
        assertThat(parsed(SettingKeys.LOAN_PERIOD_DAYS, " 21 ")).isEqualTo("21");
        assertThat(parsed(SettingKeys.LOAN_PERIOD_DAYS, "21.0")).isEqualTo("21");
        assertThat(parsed(SettingKeys.LOAN_MAX_RENEWALS, "0")).isEqualTo("0");
        assertThat(parsed(SettingKeys.FINE_PER_DAY, "7000.50")).isEqualTo("7000.5");
        assertThat(parsed(SettingKeys.FINE_PER_DAY, "1E+3")).isEqualTo("1000");
        assertThat(parsed(SettingKeys.FINE_BLOCK_THRESHOLD, "0.00")).isEqualTo("0");
    }

    @Test
    void theRangeIncludesBothEnds() {
        assertThat(parsed(SettingKeys.LOAN_PERIOD_DAYS, "1")).isEqualTo("1");
        assertThat(parsed(SettingKeys.LOAN_PERIOD_DAYS, "90")).isEqualTo("90");
        assertThat(parsed(SettingKeys.FINE_BLOCK_THRESHOLD, "10000000")).isEqualTo("10000000");
    }

    @Test
    void badValuesAreFieldErrorsOnValue() {
        assertError(SettingKeys.LOAN_PERIOD_DAYS, "abc", "must be a number");
        assertError(SettingKeys.LOAN_PERIOD_DAYS, "Infinity", "must be a number");
        assertError(SettingKeys.LOAN_PERIOD_DAYS, null, "must be a number");
        assertError(SettingKeys.LOAN_PERIOD_DAYS, "14.5", "must be an integer");
        assertError(SettingKeys.LOAN_PERIOD_DAYS, "0.5", "must be an integer");
        assertError(SettingKeys.FINE_PER_DAY, "1000.005", "must have at most 2 decimal places");
        assertError(SettingKeys.LOAN_PERIOD_DAYS, "0", "must be between 1 and 90");
        assertError(SettingKeys.LOAN_PERIOD_DAYS, "91", "must be between 1 and 90");
        assertError(SettingKeys.FINE_PER_DAY, "-1", "must be between 0 and 1000000");
        assertError(SettingKeys.FINE_PER_DAY, "1e999999999", "must be between 0 and 1000000");
    }

    private static String parsed(SettingKeys key, String value) {
        return SettingWriteService.parse(key, value).toPlainString();
    }

    private static void assertError(SettingKeys key, String value, String message) {
        assertThatThrownBy(() -> SettingWriteService.parse(key, value))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFieldErrors())
                        .containsExactly(new FieldErrorItem("value", message)));
    }
}
