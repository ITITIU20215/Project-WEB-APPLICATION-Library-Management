package com.library.setting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.library.audit.service.AuditService;
import com.library.circulation.gateway.LoanRules;
import com.library.common.ApiException;
import com.library.common.ValidationException;
import com.library.common.security.CurrentUser;
import com.library.config.CacheConfig;
import com.library.config.ClockConfig;
import com.library.config.JpaAuditingConfig;
import com.library.setting.dto.SettingResponse;
import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import com.library.setting.service.SettingService;
import com.library.setting.service.SettingWriteService;
import com.library.setting.service.SettingsLoanRules;
import com.library.user.entity.Role;
import com.library.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F09 updates against a real MySQL with the V10 defaults. Each test rolls back, except the cache tests,
 * which commit and put the default back. Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SettingWriteService.class, SettingService.class, SettingsLoanRules.class, CacheConfig.class, ClockConfig.class,
        JpaAuditingConfig.class})
@Testcontainers(disabledWithoutDocker = true)
class SettingWriteIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired SettingWriteService writeService;
    @Autowired SettingService settingService;
    @Autowired SettingRepository settings;
    @Autowired UserRepository users;
    @Autowired CacheManager cacheManager;
    @Autowired LoanRules loanRules;

    @MockitoBean AuditService audit;

    @Test
    void anAdminChangesTheLoanPeriod() {
        CurrentUser admin = admin();

        SettingResponse saved = writeService.update("loan.period.days", " 21 ", admin);

        assertThat(saved.value()).isEqualTo("21");
        assertThat(saved.updatedBy().id()).isEqualTo(admin.id());
        assertThat(saved.updatedBy().fullName()).isEqualTo("System Administrator");
        assertThat(saved.updatedAt()).isNotNull();
        Setting row = settings.findById("loan.period.days").orElseThrow();
        assertThat(row.getSettingValue()).isEqualTo("21");
        assertThat(row.getUpdatedBy().getId()).isEqualTo(admin.id());
        verify(audit).record("SETTING_CHANGED", "SETTING", null,
                Map.of("key", "loan.period.days", "from", "14", "to", "21"));
    }

    @Test
    void aFineIsStoredWithoutTrailingZeros() {
        assertThat(writeService.update("fine.per.day", "7000.50", admin()).value()).isEqualTo("7000.5");
        assertThat(settings.findById("fine.per.day").orElseThrow().getSettingValue()).isEqualTo("7000.5");
    }

    @Test
    void theSameNumberChangesNothing() {
        SettingResponse same = writeService.update("fine.per.day", "5000.00", admin());

        assertThat(same.value()).isEqualTo("5000");
        assertThat(same.updatedBy()).isNull();
        verifyNoInteractions(audit);
    }

    @Test
    void anUnknownKeyIs404AndABadValueIsAFieldError() {
        assertThatThrownBy(() -> writeService.update("loan.max", "3", admin()))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(404);
                    assertThat(e.getCode()).isEqualTo("SETTING_NOT_FOUND");
                });
        assertThatThrownBy(() -> writeService.update("loan.period.days", "0", admin()))
                .isInstanceOf(ValidationException.class);
        assertThat(settings.findById("loan.period.days").orElseThrow().getSettingValue()).isEqualTo("14");
        verifyNoInteractions(audit);
    }

    @Test
    void theCachedValueChangesOnceTheUpdateCommits() {
        CurrentUser admin = admin();
        assertThat(settingService.getInt(SettingKeys.HOLD_PICKUP_DAYS)).isEqualTo(3);
        assertThat(settingService.getDecimal(SettingKeys.FINE_PER_DAY)).isEqualByComparingTo("5000");
        try {
            writeService.update("hold.pickup.days", "5", admin);
            assertThat(settingService.getInt(SettingKeys.HOLD_PICKUP_DAYS)).isEqualTo(3);

            TestTransaction.flagForCommit();
            TestTransaction.end();

            assertThat(settingService.getInt(SettingKeys.HOLD_PICKUP_DAYS)).isEqualTo(5);
            assertThat(settingService.getDecimal(SettingKeys.FINE_PER_DAY)).isEqualTo(new BigDecimal("5000"));
        } finally {
            if (!TestTransaction.isActive()) {
                TestTransaction.start();
            }
            Setting row = settings.findById("hold.pickup.days").orElseThrow();
            row.setSettingValue("3");
            row.setUpdatedBy(null);
            settings.saveAndFlush(row);
            TestTransaction.flagForCommit();
            TestTransaction.end();
            cacheManager.getCache(SettingService.CACHE).clear();
        }
    }

    @Test
    void theNextCheckoutUsesTheNewLoanPeriod() {
        CurrentUser admin = admin();
        assertThat(loanRules.loanPeriodDays()).isEqualTo(14);
        try {
            writeService.update("loan.period.days", "21", admin);
            TestTransaction.flagForCommit();
            TestTransaction.end();

            assertThat(loanRules.loanPeriodDays()).isEqualTo(21);
            assertThat(loanRules.maxActiveLoans()).isEqualTo(5);
            assertThat(loanRules.maxRenewals()).isEqualTo(2);
        } finally {
            if (!TestTransaction.isActive()) {
                TestTransaction.start();
            }
            Setting row = settings.findById("loan.period.days").orElseThrow();
            row.setSettingValue("14");
            row.setUpdatedBy(null);
            settings.saveAndFlush(row);
            TestTransaction.flagForCommit();
            TestTransaction.end();
            cacheManager.getCache(SettingService.CACHE).clear();
        }
    }

    private CurrentUser admin() {
        return new CurrentUser(users.findByEmail("admin@library.local").orElseThrow().getId(), Role.ADMIN);
    }
}
