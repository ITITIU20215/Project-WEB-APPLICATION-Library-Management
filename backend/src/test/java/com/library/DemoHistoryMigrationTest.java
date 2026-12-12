package com.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.library.config.ClockConfig;
import com.library.config.JpaAuditingConfig;
import com.library.fine.repository.FineRepository;
import com.library.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Runs db/migration plus the demo history in db/demo, as the app does, and checks that the demo
 * data obeys the rules the services enforce. Skipped when Docker is not available.
 */
@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.locations=classpath:db/migration,classpath:db/demo"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ClockConfig.class, JpaAuditingConfig.class})
@Testcontainers(disabledWithoutDocker = true)
class DemoHistoryMigrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired FineRepository fines;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    @Test
    void addsBooksMembersAndHistory() {
        assertThat(count("SELECT COUNT(*) FROM books")).isEqualTo(40);
        assertThat(count("SELECT COUNT(*) FROM book_copies")).isEqualTo(100);
        assertThat(count("SELECT COUNT(*) FROM users WHERE role = 'MEMBER'")).isEqualTo(15);
        assertThat(count("SELECT COUNT(*) FROM loans WHERE status = 'ACTIVE'")).isEqualTo(16);
        assertThat(count("SELECT COUNT(*) FROM loans WHERE status = 'RETURNED'")).isEqualTo(25);
        assertThat(count("SELECT COUNT(*) FROM fines")).isEqualTo(6);
        assertThat(count("SELECT COUNT(*) FROM reservations")).isEqualTo(6);
        assertThat(count("SELECT COUNT(*) FROM notifications")).isEqualTo(7);
        assertThat(count("SELECT COUNT(*) FROM reviews")).isEqualTo(10);
        assertThat(count("SELECT COUNT(*) FROM wishlist_items")).isEqualTo(4);
        assertThat(count("SELECT COUNT(*) FROM books b WHERE NOT EXISTS "
                + "(SELECT 1 FROM book_authors a WHERE a.book_id = b.id)")).isZero();
        assertThat(count("SELECT COUNT(*) FROM books b WHERE NOT EXISTS "
                + "(SELECT 1 FROM book_categories c WHERE c.book_id = b.id)")).isZero();
    }

    @Test
    void keepsVietnameseText() {
        assertThat(users.findByEmail("member4@library.local").orElseThrow().getFullName())
                .isEqualTo("Lê Hoàng Dũng");
        assertThat(jdbc.queryForObject(
                "SELECT title FROM books WHERE isbn = '9786045500200'", String.class))
                .isEqualTo("Tôi Thấy Hoa Vàng Trên Cỏ Xanh");
        assertThat(jdbc.queryForObject(
                "SELECT a.name FROM authors a JOIN book_authors ba ON ba.author_id = a.id "
                        + "JOIN books b ON b.id = ba.book_id WHERE b.isbn = '9786045500095'", String.class))
                .isEqualTo("Đỗ Xuân Lôi");
    }

    @Test
    void newMembersLogInWithTheDocumentedPassword() {
        String hash = users.findByEmail("member15@library.local").orElseThrow().getPasswordHash();
        assertThat(new BCryptPasswordEncoder().matches("Password@123", hash)).isTrue();
    }

    @Test
    void copyStatusesMatchLoansAndHolds() {
        // Every active loan holds its copy ON_LOAN, and every ON_LOAN copy has an active loan.
        assertThat(count("SELECT COUNT(*) FROM loans l JOIN book_copies c ON c.id = l.copy_id "
                + "WHERE l.status = 'ACTIVE' AND c.status <> 'ON_LOAN'")).isZero();
        assertThat(count("SELECT COUNT(*) FROM book_copies c WHERE c.status = 'ON_LOAN' AND NOT EXISTS "
                + "(SELECT 1 FROM loans l WHERE l.copy_id = c.id AND l.status = 'ACTIVE')")).isZero();
        // The READY hold holds its copy ON_HOLD.
        assertThat(count("SELECT COUNT(*) FROM reservations r JOIN book_copies c ON c.id = r.copy_id "
                + "WHERE r.status = 'READY' AND c.status = 'ON_HOLD'")).isEqualTo(1);
        // A PENDING hold is only possible when no copy of the book is AVAILABLE.
        assertThat(count("SELECT COUNT(*) FROM reservations r WHERE r.status = 'PENDING' AND EXISTS "
                + "(SELECT 1 FROM book_copies c WHERE c.book_id = r.book_id AND c.status = 'AVAILABLE')"))
                .isZero();
    }

    @Test
    void loansFollowTheLoanRules() {
        // At most 5 active loans per member, never two of the same book.
        assertThat(count("SELECT COUNT(*) FROM (SELECT member_id FROM loans WHERE status = 'ACTIVE' "
                + "GROUP BY member_id HAVING COUNT(*) > 5) t")).isZero();
        assertThat(count("SELECT COUNT(*) FROM (SELECT l.member_id FROM loans l "
                + "JOIN book_copies c ON c.id = l.copy_id WHERE l.status = 'ACTIVE' "
                + "GROUP BY l.member_id, c.book_id HAVING COUNT(*) > 1) t")).isZero();
        // No copy is lent twice at the same time.
        assertThat(count("SELECT COUNT(*) FROM loans a JOIN loans b ON a.copy_id = b.copy_id AND a.id < b.id "
                + "WHERE a.checkout_at < COALESCE(b.returned_at, NOW(6)) "
                + "AND b.checkout_at < COALESCE(a.returned_at, NOW(6))")).isZero();
        // Overdue loans for the demo: three active loans past their due date.
        assertThat(count("SELECT COUNT(*) FROM loans WHERE status = 'ACTIVE' AND due_date < ?", today))
                .isEqualTo(3);
    }

    @Test
    void finesMatchTheLateDaysAndBlockMember5() {
        // amount = days overdue x 5,000 VND, and days overdue = return day - due date.
        assertThat(count("SELECT COUNT(*) FROM fines f JOIN loans l ON l.id = f.loan_id "
                + "WHERE f.amount <> f.days_overdue * 5000 "
                + "OR f.days_overdue <> DATEDIFF(DATE(CONVERT_TZ(l.returned_at, '+00:00', '+07:00')), l.due_date)"))
                .isZero();

        long member5 = users.findByEmail("member5@library.local").orElseThrow().getId();
        long member7 = users.findByEmail("member7@library.local").orElseThrow().getId();
        long member1 = users.findByEmail("member1@library.local").orElseThrow().getId();
        assertThat(fines.sumOutstandingByMemberId(member5)).isEqualByComparingTo(new BigDecimal("60000"));
        assertThat(fines.sumOutstandingByMemberId(member7)).isEqualByComparingTo(new BigDecimal("20000"));
        assertThat(fines.sumOutstandingByMemberId(member1)).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
