package com.library.user.query;

import com.library.circulation.entity.LoanStatus;
import com.library.fine.entity.FineStatus;
import com.library.reservation.entity.ReservationStatus;
import com.library.user.dto.UserStats;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import org.springframework.stereotype.Repository;

/**
 * The counts on the user detail page (R-04), read straight from the loan, reservation and fine tables so
 * that F02 does not change F06–F08's repositories. Same rules as the mock: active loans are those not
 * returned; pending holds wait for a copy; the outstanding amount is, over {@code UNPAID} fines, the amount
 * less what was paid.
 */
@Repository
public class UserStatsQuery {

    private final EntityManager entityManager;

    public UserStatsQuery(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public UserStats of(Long userId) {
        long loans = entityManager.createQuery(
                        "select count(l) from Loan l where l.member.id = :id and l.status = :active", Long.class)
                .setParameter("id", userId)
                .setParameter("active", LoanStatus.ACTIVE)
                .getSingleResult();
        long holds = entityManager.createQuery(
                        "select count(r) from Reservation r where r.member.id = :id and r.status = :pending",
                        Long.class)
                .setParameter("id", userId)
                .setParameter("pending", ReservationStatus.PENDING)
                .getSingleResult();
        return new UserStats(loans, holds, outstandingFines(userId));
    }

    /** Sum over the member's {@code UNPAID} fines of the amount less its payments; 0 when none. */
    public BigDecimal outstandingFines(Long userId) {
        BigDecimal owed = entityManager.createQuery("""
                        select sum(f.amount - coalesce((select sum(p.amount) from FinePayment p where p.fine = f), 0))
                        from Fine f
                        where f.member.id = :id and f.status = :unpaid""", BigDecimal.class)
                .setParameter("id", userId)
                .setParameter("unpaid", FineStatus.UNPAID)
                .getSingleResult();
        return owed == null ? BigDecimal.ZERO : owed;
    }
}
