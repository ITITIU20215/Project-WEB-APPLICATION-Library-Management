package com.library.report.repository;

import com.library.circulation.entity.Loan;
import com.library.reservation.entity.ReservationStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * F10 read-only aggregates over loans, holds and fines. Every range is {@code [start, end)} in UTC, as the
 * timestamp columns are; the service turns library days into these bounds.
 */
public interface ReportRepository extends Repository<Loan, Long> {

    @Query("select count(l) from Loan l where l.checkoutAt >= :start and l.checkoutAt < :end")
    long countCheckouts(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select count(l) from Loan l where l.returnedAt >= :start and l.returnedAt < :end")
    long countReturns(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select count(l) from Loan l where l.status = com.library.circulation.entity.LoanStatus.ACTIVE")
    long countActiveLoans();

    @Query("""
            select count(l) from Loan l
            where l.status = com.library.circulation.entity.LoanStatus.ACTIVE and l.dueDate < :today""")
    long countOverdueLoans(@Param("today") LocalDate today);

    @Query("select count(r) from Reservation r where r.status = :status")
    long countHolds(@Param("status") ReservationStatus status);

    @Query("select coalesce(sum(f.amount), 0) from Fine f where f.status = com.library.fine.entity.FineStatus.UNPAID")
    BigDecimal sumUnpaidFineAmounts();

    @Query("""
            select coalesce(sum(p.amount), 0) from FinePayment p
            where p.fine.status = com.library.fine.entity.FineStatus.UNPAID""")
    BigDecimal sumPaidOnUnpaidFines();

    @Query("select count(b) from Book b")
    long countBooks();

    @Query("select count(c) from BookCopy c")
    long countCopies();

    /** Checkout times in the range, for the per-day counts (at most a month of loans). */
    @Query("select l.checkoutAt from Loan l where l.checkoutAt >= :start and l.checkoutAt < :end")
    List<LocalDateTime> checkoutTimes(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select l.returnedAt from Loan l where l.returnedAt >= :start and l.returnedAt < :end")
    List<LocalDateTime> returnTimes(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** Renewals of the loans checked out in the range (BR-2: an approximation). */
    @Query("select coalesce(sum(l.renewCount), 0) from Loan l where l.checkoutAt >= :start and l.checkoutAt < :end")
    long sumRenewals(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select count(distinct l.member.id) from Loan l where l.checkoutAt >= :start and l.checkoutAt < :end")
    long countBorrowers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select coalesce(sum(f.amount), 0) from Fine f where f.createdAt >= :start and f.createdAt < :end")
    BigDecimal sumFinesCreated(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("select coalesce(sum(p.amount), 0) from FinePayment p where p.paidAt >= :start and p.paidAt < :end")
    BigDecimal sumFinesCollected(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** Overdue loans with their copy, book and member, most days overdue first. */
    @Query(value = """
            select l from Loan l join fetch l.copy c join fetch c.book join fetch l.member
            where l.status = com.library.circulation.entity.LoanStatus.ACTIVE and l.dueDate < :today
            order by l.dueDate, l.id""",
            countQuery = """
            select count(l) from Loan l
            where l.status = com.library.circulation.entity.LoanStatus.ACTIVE and l.dueDate < :today""")
    Page<Loan> findOverdue(@Param("today") LocalDate today, Pageable pageable);

    /** Books by the number of loans checked out in the range; ties by title, then id. */
    @Query("""
            select new com.library.report.repository.BookLoanCount(b.id, b.title, count(l))
            from Loan l join l.copy c join c.book b
            where l.checkoutAt >= :start and l.checkoutAt < :end
            group by b.id, b.title
            order by count(l) desc, b.title, b.id""")
    List<BookLoanCount> topBooks(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            Limit limit);

    /** Members with at least one checkout in the range, most loans first; ties by name, then id. */
    @Query(value = """
            select new com.library.report.repository.MemberLoanCount(m.id, m.fullName, m.email, count(l))
            from Loan l join l.member m
            where l.checkoutAt >= :start and l.checkoutAt < :end
            group by m.id, m.fullName, m.email
            order by count(l) desc, m.fullName, m.id""",
            countQuery = """
            select count(distinct l.member.id) from Loan l
            where l.checkoutAt >= :start and l.checkoutAt < :end""")
    Page<MemberLoanCount> activeMembers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            Pageable pageable);
}
