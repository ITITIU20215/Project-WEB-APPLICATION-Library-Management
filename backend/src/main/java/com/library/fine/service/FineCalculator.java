package com.library.fine.service;

import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FineCalculator {

    private static final String FINE_PER_DAY_KEY = "fine.per.day";
    private static final BigDecimal DEFAULT_FINE_PER_DAY = new BigDecimal("5000");

    private final SettingRepository settingRepository;

    public int daysOverdue(LocalDate dueDate, LocalDate returnDate) {
        if (dueDate == null || returnDate == null || !returnDate.isAfter(dueDate)) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(dueDate, returnDate);
    }

    public BigDecimal calculateAmount(int daysOverdue) {
        if (daysOverdue <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(daysOverdue).multiply(finePerDay());
    }

    public BigDecimal finePerDay() {
        return settingRepository
                .findById(FINE_PER_DAY_KEY)
                .map(Setting::getSettingValue)
                .map(
                        v -> {
                            try {
                                return new BigDecimal(v.trim());
                            } catch (NumberFormatException ex) {
                                return DEFAULT_FINE_PER_DAY;
                            }
                        })
                .orElse(DEFAULT_FINE_PER_DAY);
    }
}
