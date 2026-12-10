package com.library.report.service;

import com.library.circulation.entity.Loan;
import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import com.library.common.ValidationException;
import com.library.report.dto.ActiveMembersResponse;
import com.library.report.dto.CirculationResponse;
import com.library.report.dto.DashboardResponse;
import com.library.report.dto.OverdueRow;
import com.library.report.dto.ReportBook;
import com.library.report.dto.TopBookRow;
import com.library.report.repository.BookLoanCount;
import com.library.report.repository.ReportRepository;
import com.library.reservation.entity.ReservationStatus;
import com.library.setting.SettingKeys;
import com.library.setting.service.SettingService;
import com.library.user.entity.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F10 reports. Days are the library's ({@code app.timezone}); each day becomes a UTC range for the timestamp
 * columns. Paged reports keep their own order and ignore any {@code sort}.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 50;

    private final ReportRepository reports;
    private final SettingService settings;
    private final LibraryTime time;

    public ReportService(ReportRepository reports, SettingService settings, LibraryTime time) {
        this.reports = reports;
        this.settings = settings;
        this.time = time;
    }

    /** BR-1: today's figures. */
    public DashboardResponse dashboard() {
        LocalDate today = time.today();
        LocalDateTime start = time.startOfDayUtc(today);
        LocalDateTime end = time.startOfDayUtc(today.plusDays(1));
        BigDecimal unpaid = reports.sumUnpaidFineAmounts().subtract(reports.sumPaidOnUnpaidFines());
        return new DashboardResponse(today,
                reports.countCheckouts(start, end),
                reports.countReturns(start, end),
                reports.countActiveLoans(),
                reports.countOverdueLoans(today),
                reports.countHolds(ReservationStatus.READY),
                reports.countHolds(ReservationStatus.PENDING),
                unpaid,
                reports.countBooks(),
                reports.countCopies());
    }

    /** BR-2: checkouts and returns per day of {@code month} (default: this month), with the month's totals. */
    public CirculationResponse circulation(String month) {
        YearMonth ym = month == null || month.isBlank() ? YearMonth.from(time.today()) : ReportPeriod.parseMonth(month);
        ReportPeriod period = ReportPeriod.ofMonth(ym);
        LocalDateTime start = start(period);
        LocalDateTime end = end(period);

        Map<LocalDate, long[]> byDay = new LinkedHashMap<>();
        for (LocalDate d = period.from(); !d.isAfter(period.to()); d = d.plusDays(1)) {
            byDay.put(d, new long[2]);
        }
        List<LocalDateTime> checkouts = reports.checkoutTimes(start, end);
        List<LocalDateTime> returns = reports.returnTimes(start, end);
        checkouts.forEach(at -> byDay.get(libraryDay(at))[0]++);
        returns.forEach(at -> byDay.get(libraryDay(at))[1]++);

        List<CirculationResponse.Day> days = new ArrayList<>(byDay.size());
        byDay.forEach((day, counts) -> days.add(new CirculationResponse.Day(day, counts[0], counts[1])));
        CirculationResponse.Totals totals = new CirculationResponse.Totals(
                checkouts.size(),
                returns.size(),
                reports.sumRenewals(start, end),
                reports.countBorrowers(start, end),
                reports.sumFinesCreated(start, end),
                reports.sumFinesCollected(start, end));
        return new CirculationResponse(ym.toString(), days, totals);
    }

    /** BR-3: active loans past their due date, most days overdue first, with an estimated fine. */
    public PageResponse<OverdueRow> overdue(Pageable pageable) {
        LocalDate today = time.today();
        BigDecimal perDay = settings.getDecimal(SettingKeys.FINE_PER_DAY);
        return PageResponse.from(reports.findOverdue(today, unsorted(pageable)).map(loan -> {
            long days = ChronoUnit.DAYS.between(loan.getDueDate(), today);
            return new OverdueRow(loan.getId(), member(loan.getMember()), book(loan), loan.getCopy().getBarcode(),
                    loan.getDueDate(), days, perDay.multiply(BigDecimal.valueOf(days)));
        }));
    }

    /** BR-4: the most borrowed books of the period, {@code limit} 1–50 (default 10). */
    public List<TopBookRow> topBooks(ReportPeriodQuery query, Integer limit) {
        int max = limit == null ? DEFAULT_LIMIT : limit;
        if (max < 1 || max > MAX_LIMIT) {
            throw ValidationException.of("limit", "must be between 1 and " + MAX_LIMIT);
        }
        ReportPeriod period = query.resolve(time.today());
        List<BookLoanCount> rows = reports.topBooks(start(period), end(period), Limit.of(max));
        List<TopBookRow> ranked = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            BookLoanCount row = rows.get(i);
            ranked.add(new TopBookRow(i + 1, new ReportBook(row.bookId(), row.title()), row.loanCount()));
        }
        return ranked;
    }

    /** BR-5: members with at least one checkout in the period, most loans first. */
    public ActiveMembersResponse activeMembers(ReportPeriodQuery query, Pageable pageable) {
        ReportPeriod period = query.resolve(time.today());
        PageResponse<ActiveMembersResponse.Row> page = PageResponse.from(
                reports.activeMembers(start(period), end(period), unsorted(pageable)).map(row ->
                        new ActiveMembersResponse.Row(
                                new ActiveMembersResponse.Member(row.memberId(), row.fullName(), row.email()),
                                row.loanCount())));
        return new ActiveMembersResponse(page.totalElements(), page);
    }

    private LocalDateTime start(ReportPeriod period) {
        return time.startOfDayUtc(period.from());
    }

    private LocalDateTime end(ReportPeriod period) {
        return time.startOfDayUtc(period.to().plusDays(1));
    }

    private LocalDate libraryDay(LocalDateTime utc) {
        return utc.toInstant(ZoneOffset.UTC).atZone(time.zone()).toLocalDate();
    }

    private static Pageable unsorted(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }

    private static OverdueRow.Member member(User user) {
        return new OverdueRow.Member(user.getId(), user.getFullName(), user.getEmail(), user.getPhone());
    }

    private static ReportBook book(Loan loan) {
        return new ReportBook(loan.getCopy().getBook().getId(), loan.getCopy().getBook().getTitle());
    }
}
