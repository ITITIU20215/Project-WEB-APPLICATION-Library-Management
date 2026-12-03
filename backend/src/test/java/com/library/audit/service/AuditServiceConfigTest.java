package com.library.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AuditServiceConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AuditServiceConfig.class);

    @Test
    void usesTheNoOpWhenNoRealAuditServiceExists() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(AuditService.class);
            AuditService audit = context.getBean(AuditService.class);
            assertThat(audit).isInstanceOf(NoOpAuditService.class);
            assertThatCode(() -> audit.record("SETTING_CHANGED", "SETTING", null,
                    Map.of("key", "loan.period.days", "from", 14, "to", 21))).doesNotThrowAnyException();
            assertThatCode(() -> audit.record("LOAN_CHECKOUT", "LOAN", 7L, null)).doesNotThrowAnyException();
        });
    }

    /** Like F13's {@code @Service}: registered by component scan before configuration beans load. */
    @Test
    void backsOffWhenARealAuditServiceComponentExists() {
        runner.withBean(RecordingAuditService.class).run(context -> {
            assertThat(context).hasSingleBean(AuditService.class);
            assertThat(context.getBean(AuditService.class)).isInstanceOf(RecordingAuditService.class);
        });
    }

    static class RecordingAuditService implements AuditService {
        @Override
        public void record(String action, String entityType, Long entityId, Map<String, ?> details) {
        }
    }
}
