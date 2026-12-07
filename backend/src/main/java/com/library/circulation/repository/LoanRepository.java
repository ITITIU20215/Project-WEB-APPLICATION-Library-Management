package com.library.circulation.repository;

import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByMemberIdAndStatus(Long memberId, LoanStatus status);

    boolean existsByMemberIdAndCopyBookIdAndStatus(Long memberId, Long bookId, LoanStatus status);

    Optional<Loan> findByCopyIdAndStatus(Long copyId, LoanStatus status);

    @Query(
            value = """
                    SELECT l FROM Loan l
                    JOIN FETCH l.copy c
                    JOIN FETCH c.book b
                    JOIN FETCH l.member m
                    WHERE (:memberId IS NULL OR m.id = :memberId)
                      AND (:status IS NULL OR l.status = :status)
                      AND (:overdue IS NULL
                           OR (:overdue = true AND l.status = com.library.circulation.entity.LoanStatus.ACTIVE AND l.dueDate < :today)
                           OR (:overdue = false AND NOT (l.status = com.library.circulation.entity.LoanStatus.ACTIVE AND l.dueDate < :today)))
                    """,
            countQuery = """
                    SELECT COUNT(l) FROM Loan l
                    WHERE (:memberId IS NULL OR l.member.id = :memberId)
                      AND (:status IS NULL OR l.status = :status)
                      AND (:overdue IS NULL
                           OR (:overdue = true AND l.status = com.library.circulation.entity.LoanStatus.ACTIVE AND l.dueDate < :today)
                           OR (:overdue = false AND NOT (l.status = com.library.circulation.entity.LoanStatus.ACTIVE AND l.dueDate < :today)))
                    """)
    Page<Loan> findFiltered(
            @Param("memberId") Long memberId,
            @Param("status") LoanStatus status,
            @Param("overdue") Boolean overdue,
            @Param("today") LocalDate today,
            Pageable pageable);
}
