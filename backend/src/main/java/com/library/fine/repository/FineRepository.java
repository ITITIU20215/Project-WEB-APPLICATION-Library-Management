package com.library.fine.repository;

import com.library.fine.entity.Fine;
import com.library.fine.entity.FineStatus;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FineRepository extends JpaRepository<Fine, Long> {

    Optional<Fine> findByLoanId(Long loanId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM Fine f WHERE f.id = :id")
    Optional<Fine> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(f.amount), 0) - COALESCE((
                SELECT SUM(p.amount) FROM FinePayment p
                WHERE p.fine.member.id = :memberId
                  AND p.fine.status = com.library.fine.entity.FineStatus.UNPAID
            ), 0)
            FROM Fine f
            WHERE f.member.id = :memberId
              AND f.status = com.library.fine.entity.FineStatus.UNPAID
            """)
    BigDecimal sumOutstandingByMemberId(@Param("memberId") Long memberId);

    @Query("""
            SELECT f FROM Fine f
            JOIN FETCH f.member
            JOIN FETCH f.loan l
            JOIN FETCH l.copy c
            JOIN FETCH c.book
            WHERE f.member.id = :memberId
              AND (:status IS NULL OR f.status = :status)
            ORDER BY f.createdAt DESC, f.id DESC
            """)
    List<Fine> findByMemberId(
            @Param("memberId") Long memberId, @Param("status") FineStatus status);

    @Query(
            value = """
            SELECT f FROM Fine f
            JOIN FETCH f.member
            JOIN FETCH f.loan l
            JOIN FETCH l.copy c
            JOIN FETCH c.book
            WHERE (:memberId IS NULL OR f.member.id = :memberId)
              AND (:status IS NULL OR f.status = :status)
            """,
            countQuery = """
            SELECT COUNT(f) FROM Fine f
            WHERE (:memberId IS NULL OR f.member.id = :memberId)
              AND (:status IS NULL OR f.status = :status)
            """)
    Page<Fine> search(
            @Param("memberId") Long memberId,
            @Param("status") FineStatus status,
            Pageable pageable);
}
