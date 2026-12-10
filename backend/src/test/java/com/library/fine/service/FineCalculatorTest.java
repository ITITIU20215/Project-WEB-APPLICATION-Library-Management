package com.library.fine.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FineCalculatorTest {

    @Mock private SettingRepository settingRepository;

    @InjectMocks private FineCalculator calculator;

    @Test
    void daysOverdue_zeroWhenReturnedOnOrBeforeDueDate() {
        LocalDate due = LocalDate.of(2026, 12, 7);
        assertThat(calculator.daysOverdue(due, due)).isZero();
        assertThat(calculator.daysOverdue(due, due.minusDays(2))).isZero();
        assertThat(calculator.calculateAmount(0)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void daysOverdue_acrossMonthBoundary() {
        LocalDate due = LocalDate.of(2026, 11, 29);
        LocalDate returned = LocalDate.of(2026, 12, 3);
        Setting setting = new Setting();
        setting.setSettingValue("5000");
        when(settingRepository.findById("fine.per.day")).thenReturn(Optional.of(setting));

        int days = calculator.daysOverdue(due, returned);
        assertThat(days).isEqualTo(4);
        assertThat(calculator.calculateAmount(days)).isEqualByComparingTo("20000");
    }
}
