package com.library.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import com.library.report.dto.ActiveMembersResponse;
import com.library.report.dto.CirculationResponse;
import com.library.report.dto.DashboardResponse;
import com.library.report.dto.OverdueRow;
import com.library.report.dto.TopBookRow;
import com.library.report.service.ReportPeriodQuery;
import com.library.report.service.ReportService;
import com.library.setting.service.SettingService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F10 reports against a real MySQL with the V4/V14 books, copies and members. Today is 2026-11-20 in
 * Vietnam (UTC+7). Loans sit on both sides of the day and month edges, which differ from the UTC ones.
 * Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ReportService.class, SettingService.class, LibraryTime.class})
@Testcontainers(disabledWithoutDocker = true)
class ReportIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @TestConfiguration
    static class FixedClock {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-20T03:00:00Z"), ZoneOffset.UTC);
        }

        @Bean
        ZoneId libraryZone() {
            return ZoneId.of("Asia/Ho_Chi_Minh");
        }
    }

    private static final ReportPeriodQuery NOVEMBER = new ReportPeriodQuery("2026-11", null, null);

    @Autowired ReportService reports;
    @Autowired JdbcTemplate jdbc;

    private long overdue5;
    private long overdue2;

    @BeforeEach
    void seed() {
        // Times are UTC; the comment gives the library day.
        loan("LIB-0001-1", "member1", "2026-11-20T01:00", "2026-12-04", null, 0);              // 20 Nov
        loan("LIB-0001-2", "member2", "2026-11-19T18:30", "2026-12-04", null, 0);              // 20 Nov, 01:30
        overdue5 = loan("LIB-0002-1", "member1", "2026-11-01T00:00", "2026-11-15", null, 1);   // 1 Nov
        long returned = loan("LIB-0001-3", "member1", "2026-10-31T17:30", "2026-11-14",      // 1 Nov, 00:30
                "2026-11-20T02:00", 2);                                                        // back 20 Nov
        overdue2 = loan("LIB-0002-2", "member2", "2026-10-31T16:30", "2026-11-18", null, 0);   // 31 Oct, 23:30
        loan("LIB-0003-1", "member2", "2026-11-30T16:30", "2026-12-14", null, 0);              // 30 Nov, 23:30

        long unpaid = fine(returned, "member1", "30000.00", "UNPAID", "2026-11-20T02:00");
        payment(unpaid, "10000.00", "2026-11-20T02:05");
        long paid = fine(overdue5, "member1", "4000.00", "PAID", "2026-10-15T00:00");
        payment(paid, "4000.00", "2026-11-02T00:00");

        hold(4, "member1", "READY", "LIB-0004-1");
        hold(5, "member1", "PENDING", null);
        hold(5, "member2", "PENDING", null);
    }

    @Test
    void theDashboardCountsTodayInTheLibraryZone() {
        DashboardResponse d = reports.dashboard();

        assertThat(d.date()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(d.checkoutsToday()).isEqualTo(2);
        assertThat(d.returnsToday()).isEqualTo(1);
        assertThat(d.activeLoans()).isEqualTo(5);
        assertThat(d.overdueLoans()).isEqualTo(2);
        assertThat(d.holdsReady()).isEqualTo(1);
        assertThat(d.holdsPending()).isEqualTo(2);
        assertThat(d.unpaidFines()).isEqualByComparingTo("20000");
        assertThat(d.totalBooks()).isEqualTo(count("books"));
        assertThat(d.totalCopies()).isEqualTo(count("book_copies"));
    }

    @Test
    void theCirculationHasEveryDayOfTheMonth() {
        CirculationResponse c = reports.circulation("2026-11");

        assertThat(c.month()).isEqualTo("2026-11");
        assertThat(c.days()).hasSize(30);
        assertThat(c.days().get(0)).isEqualTo(day("2026-11-01", 2, 0));
        assertThat(c.days().get(19)).isEqualTo(day("2026-11-20", 2, 1));
        assertThat(c.days().get(29)).isEqualTo(day("2026-11-30", 1, 0));
        assertThat(c.days().stream().mapToLong(CirculationResponse.Day::checkouts).sum()).isEqualTo(5);
        assertThat(c.totals().checkouts()).isEqualTo(5);
        assertThat(c.totals().returns()).isEqualTo(1);
        assertThat(c.totals().renewals()).isEqualTo(3);
        assertThat(c.totals().borrowers()).isEqualTo(2);
        assertThat(c.totals().finesCreated()).isEqualByComparingTo("30000");
        assertThat(c.totals().finesCollected()).isEqualByComparingTo("14000");

        CirculationResponse october = reports.circulation("2026-10");
        assertThat(october.days()).hasSize(31);
        assertThat(october.days().get(30)).isEqualTo(day("2026-10-31", 1, 0));
        assertThat(october.totals().finesCreated()).isEqualByComparingTo("4000");
        assertThat(october.totals().finesCollected()).isEqualByComparingTo("0");
    }

    @Test
    void aMonthWithoutLoansIsAllZeros() {
        for (String month : new String[] {"2027-02", "9999-12", "0001-01"}) {
            CirculationResponse c = reports.circulation(month);
            assertThat(c.days()).as(month).allMatch(d -> d.checkouts() == 0 && d.returns() == 0);
            assertThat(c.totals().checkouts()).isZero();
            assertThat(c.totals().finesCollected()).isEqualByComparingTo("0");
        }
        assertThat(reports.circulation(null).month()).isEqualTo("2026-11");
    }

    @Test
    void theMostOverdueLoanComesFirstWithItsEstimatedFine() {
        PageResponse<OverdueRow> page = reports.overdue(PageRequest.of(0, 20));

        assertThat(page.totalElements()).isEqualTo(2);
        OverdueRow first = page.content().get(0);
        assertThat(first.loanId()).isEqualTo(overdue5);
        assertThat(first.daysOverdue()).isEqualTo(5);
        assertThat(first.estimatedFine()).isEqualByComparingTo("25000");
        assertThat(first.barcode()).isEqualTo("LIB-0002-1");
        assertThat(first.member().email()).isEqualTo("member1@library.local");
        assertThat(first.member().phone()).isEqualTo("0901000002");
        assertThat(first.book().id()).isEqualTo(2L);
        assertThat(page.content().get(1).loanId()).isEqualTo(overdue2);
        assertThat(page.content().get(1).estimatedFine()).isEqualByComparingTo("10000");

        assertThat(reports.overdue(PageRequest.of(1, 1)).content()).extracting(OverdueRow::loanId)
                .containsExactly(overdue2);
    }

    @Test
    void topBooksRankByLoansThenTitle() {
        List<TopBookRow> top = reports.topBooks(NOVEMBER, null);

        assertThat(top).extracting(TopBookRow::rank).containsExactly(1, 2, 3);
        assertThat(top.get(0).book().id()).isEqualTo(1L);
        assertThat(top.get(0).loanCount()).isEqualTo(3);
        // Books 2 and 3 have one loan each: the database's title order decides.
        assertThat(top.subList(1, 3)).extracting(r -> r.book().id())
                .isEqualTo(jdbc.queryForList("select id from books where id in (2, 3) order by title, id", Long.class));
        assertThat(top.subList(1, 3)).extracting(TopBookRow::loanCount).containsExactly(1L, 1L);
        assertThat(reports.topBooks(NOVEMBER, 1)).hasSize(1);
        assertThat(reports.topBooks(new ReportPeriodQuery(null, LocalDate.of(2026, 10, 31),
                LocalDate.of(2026, 10, 31)), null)).extracting(r -> r.book().id()).containsExactly(2L);
    }

    @Test
    void activeMembersAreCountedOncePerPeriod() {
        ActiveMembersResponse all = reports.activeMembers(NOVEMBER, PageRequest.of(0, 20));

        assertThat(all.count()).isEqualTo(2);
        assertThat(all.members().content()).extracting(r -> r.member().email(), ActiveMembersResponse.Row::loanCount)
                .containsExactly(tuple("member1@library.local", 3L),
                        tuple("member2@library.local", 2L));

        ActiveMembersResponse second = reports.activeMembers(NOVEMBER, PageRequest.of(1, 1));
        assertThat(second.count()).isEqualTo(2);
        assertThat(second.members().totalPages()).isEqualTo(2);
        assertThat(second.members().content()).extracting(r -> r.member().email())
                .containsExactly("member2@library.local");
    }

    private long loan(String barcode, String member, String checkoutAt, String due, String returnedAt, int renews) {
        jdbc.update("""
                insert into loans (copy_id, member_id, issued_by, checkout_at, due_date, returned_at, returned_to,
                                   renew_count, status, created_at, updated_at)
                values ((select id from book_copies where barcode = ?), (select id from users where email = ?),
                        (select id from users where email = 'librarian@library.local'), ?, ?, ?,
                        (select id from users where email = ? and ? is not null), ?, ?, ?, ?)""",
                barcode, member + "@library.local", at(checkoutAt), LocalDate.parse(due), at(returnedAt),
                "librarian@library.local", returnedAt, renews, returnedAt == null ? "ACTIVE" : "RETURNED",
                at(checkoutAt), at(checkoutAt));
        return jdbc.queryForObject("select max(id) from loans", Long.class);
    }

    private long fine(long loanId, String member, String amount, String status, String createdAt) {
        jdbc.update("""
                insert into fines (loan_id, member_id, days_overdue, amount, status, created_at, updated_at)
                values (?, (select id from users where email = ?), 1, ?, ?, ?, ?)""",
                loanId, member + "@library.local", new BigDecimal(amount), status, at(createdAt),
                at(createdAt));
        return jdbc.queryForObject("select max(id) from fines", Long.class);
    }

    private void payment(long fineId, String amount, String paidAt) {
        jdbc.update("""
                insert into fine_payments (fine_id, amount, method, received_by, paid_at)
                values (?, ?, 'CASH', (select id from users where email = 'librarian@library.local'), ?)""",
                fineId, new BigDecimal(amount), at(paidAt));
    }

    private void hold(long bookId, String member, String status, String barcode) {
        jdbc.update("""
                insert into reservations (book_id, member_id, copy_id, status, created_at, updated_at)
                values (?, (select id from users where email = ?), (select id from book_copies where barcode = ?),
                        ?, ?, ?)""",
                bookId, member + "@library.local", barcode, status, at("2026-11-19T00:00"), at("2026-11-19T00:00"));
    }

    private long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private static LocalDateTime at(String utc) {
        return utc == null ? null : LocalDateTime.parse(utc);
    }

    private static CirculationResponse.Day day(String date, long checkouts, long returns) {
        return new CirculationResponse.Day(LocalDate.parse(date), checkouts, returns);
    }
}
