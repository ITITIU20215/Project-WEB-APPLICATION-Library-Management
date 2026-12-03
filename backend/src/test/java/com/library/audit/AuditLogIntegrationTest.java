package com.library.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.library.audit.dto.AuditLogFilter;
import com.library.audit.dto.AuditLogResponse;
import com.library.audit.repository.AuditLogRepository;
import com.library.audit.service.AuditLogService;
import com.library.audit.service.AuditService;
import com.library.audit.service.AuditServiceImpl;
import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.config.JpaAuditingConfig;
import com.library.user.entity.User;
import com.library.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F13 against a real MySQL: entries are written in the caller's transaction and read back with every
 * filter. Tests commit for real (no per-test transaction), so a rollback can be observed; entries are
 * deleted after each test. Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Import({AuditServiceImpl.class, AuditLogService.class, LibraryTime.class, JpaAuditingConfig.class,
        AuditLogIntegrationTest.FixedTime.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers(disabledWithoutDocker = true)
class AuditLogIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    /** A clock the test moves, so each entry gets a known {@code created_at}. */
    static class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-12-03T02:00:00Z");

        void set(String instant) {
            now = Instant.parse(instant);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        MovableClock clock() {
            return new MovableClock();
        }

        @Bean
        ZoneId libraryZone() {
            return ZoneId.of("Asia/Ho_Chi_Minh");
        }
    }

    @Autowired AuditService audit;
    @Autowired AuditLogService auditLogs;
    @Autowired AuditLogRepository repository;
    @Autowired UserRepository users;
    @Autowired MovableClock clock;
    @Autowired PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private User admin;
    private User librarian;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        admin = users.findByEmail("admin@library.local").orElseThrow();
        librarian = users.findByEmail("librarian@library.local").orElseThrow();
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        repository.deleteAllInBatch();
    }

    @Test
    void recordsTheSignedInUserTheDetailsAndTheTime() {
        signIn(librarian);
        clock.set("2026-12-03T03:15:00Z");

        tx.executeWithoutResult(status -> audit.record("FINE_WAIVED", "FINE", 5L,
                Map.of("amount", 35000, "reason", "Bệnh")));

        AuditLogResponse entry = single(search(new AuditLogFilter(null, null, null, null, null, null)));
        assertThat(entry.action()).isEqualTo("FINE_WAIVED");
        assertThat(entry.entityType()).isEqualTo("FINE");
        assertThat(entry.entityId()).isEqualTo(5L);
        assertThat(entry.actor()).isEqualTo(new AuditLogResponse.Actor(librarian.getId(), librarian.getFullName()));
        assertThat(entry.details().get("amount").asInt()).isEqualTo(35000);
        assertThat(entry.details().get("reason").asString()).isEqualTo("Bệnh");
        assertThat(entry.createdAt()).isEqualTo(Instant.parse("2026-12-03T03:15:00Z"));
    }

    @Test
    void aScheduledJobHasNoActor() {
        tx.executeWithoutResult(status -> audit.record("HOLD_EXPIRED", "RESERVATION", 3L, null));

        AuditLogResponse entry = single(search(new AuditLogFilter(null, null, null, null, null, null)));
        assertThat(entry.actor()).isNull();
        assertThat(entry.details()).isNull();
    }

    @Test
    void aRolledBackActionLeavesNoEntry() {
        signIn(admin);

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            audit.record("SETTING_CHANGED", "SETTING", null, Map.of("key", "loan.period.days", "from", "14",
                    "to", "21"));
            throw new IllegalStateException("the action failed after recording");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(repository.count()).isZero();
    }

    @Test
    void recordingOutsideATransactionIsRefused() {
        assertThatThrownBy(() -> audit.record("LOAN_CHECKOUT", "LOAN", 1L, null))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void everyFilterNarrowsTheListAndTheNewestComesFirst() {
        signIn(librarian);
        at("2026-12-01T02:00:00Z", "LOAN_CHECKOUT", "LOAN", 10L);
        at("2026-12-01T09:00:00Z", "LOAN_RETURN", "LOAN", 10L);
        signIn(admin);
        at("2026-12-02T03:00:00Z", "FINE_WAIVED", "FINE", 4L);
        // 00:30 on 3 December in Hanoi, still 2 December in UTC.
        at("2026-12-02T17:30:00Z", "USER_ROLE_CHANGED", "USER", 7L);
        SecurityContextHolder.clearContext();
        at("2026-12-02T17:30:00Z", "HOLD_EXPIRED", "RESERVATION", 3L);

        assertThat(actions(new AuditLogFilter(null, null, null, null, null, null)))
                .containsExactly("HOLD_EXPIRED", "USER_ROLE_CHANGED", "FINE_WAIVED", "LOAN_RETURN", "LOAN_CHECKOUT");
        assertThat(actions(new AuditLogFilter(librarian.getId(), null, null, null, null, null)))
                .containsExactly("LOAN_RETURN", "LOAN_CHECKOUT");
        assertThat(actions(new AuditLogFilter(null, "FINE_WAIVED", null, null, null, null)))
                .containsExactly("FINE_WAIVED");
        assertThat(actions(new AuditLogFilter(null, null, "LOAN", null, null, null)))
                .containsExactly("LOAN_RETURN", "LOAN_CHECKOUT");
        assertThat(actions(new AuditLogFilter(null, null, "LOAN", 10L, null, null)))
                .containsExactly("LOAN_RETURN", "LOAN_CHECKOUT");
        assertThat(actions(new AuditLogFilter(null, null, "LOAN", 11L, null, null))).isEmpty();
        assertThat(actions(new AuditLogFilter(null, null, null, null, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 2))))
                .containsExactly("FINE_WAIVED");
        assertThat(actions(new AuditLogFilter(null, null, null, null, LocalDate.of(2026, 12, 3), null)))
                .containsExactly("HOLD_EXPIRED", "USER_ROLE_CHANGED");
        assertThat(actions(new AuditLogFilter(null, null, null, null, null, LocalDate.of(2026, 12, 1))))
                .containsExactly("LOAN_RETURN", "LOAN_CHECKOUT");
        assertThat(actions(new AuditLogFilter(admin.getId(), null, null, null, LocalDate.of(2026, 12, 3),
                LocalDate.of(2026, 12, 3)))).containsExactly("USER_ROLE_CHANGED");
    }

    @Test
    void pagesKeepTheNewestFirstOrder() {
        for (int i = 1; i <= 5; i++) {
            at("2026-12-01T0" + i + ":00:00Z", "LOAN_CHECKOUT", "LOAN", (long) i);
        }

        PageResponse<AuditLogResponse> second = auditLogs.search(
                new AuditLogFilter(null, null, null, null, null, null), PageRequest.of(1, 2));

        assertThat(second.content()).extracting(AuditLogResponse::entityId).containsExactly(3L, 2L);
        assertThat(second.totalElements()).isEqualTo(5);
        assertThat(second.totalPages()).isEqualTo(3);
    }

    private void at(String instant, String action, String entityType, Long entityId) {
        clock.set(instant);
        tx.executeWithoutResult(status -> audit.record(action, entityType, entityId, null));
    }

    private static void signIn(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new CurrentUser(user.getId(), user.getRole()).toAuthentication());
    }

    private PageResponse<AuditLogResponse> search(AuditLogFilter filter) {
        return auditLogs.search(filter, PageRequest.of(0, 20));
    }

    private List<String> actions(AuditLogFilter filter) {
        return search(filter).content().stream().map(AuditLogResponse::action).toList();
    }

    private static AuditLogResponse single(PageResponse<AuditLogResponse> page) {
        assertThat(page.content()).hasSize(1);
        return page.content().get(0);
    }
}
