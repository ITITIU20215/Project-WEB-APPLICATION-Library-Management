package com.library.reservation.repository;

import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Reservation> findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(
            Long bookId, ReservationStatus status);

    long countByMemberIdAndStatusIn(Long memberId, Collection<ReservationStatus> statuses);

    boolean existsByMemberIdAndBookIdAndStatusIn(
            Long memberId, Long bookId, Collection<ReservationStatus> statuses);

    boolean existsByCopyIdAndMemberIdAndStatus(
            Long copyId, Long memberId, ReservationStatus status);

    boolean existsByBookIdAndStatus(Long bookId, ReservationStatus status);

    Optional<Reservation> findByCopyIdAndMemberIdAndStatus(
            Long copyId, Long memberId, ReservationStatus status);

    /** The READY hold a copy sits on the shelf for, member loaded (the return card shows the name). */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.member
            WHERE r.copy.id = :copyId
              AND r.status = com.library.reservation.entity.ReservationStatus.READY
            """)
    Optional<Reservation> findReadyWithMemberByCopyId(@Param("copyId") Long copyId);

    List<Reservation> findByStatusAndExpiresAtBefore(
            ReservationStatus status, LocalDate date);

    List<Reservation> findByBookIdAndStatusInOrderByCreatedAtAscIdAsc(
            Long bookId, Collection<ReservationStatus> statuses);

    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.book.id = :bookId
              AND r.status = com.library.reservation.entity.ReservationStatus.PENDING
              AND (r.createdAt < :createdAt OR (r.createdAt = :createdAt AND r.id < :id))
            """)
    long countPendingAhead(
            @Param("bookId") Long bookId,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("id") Long id);

    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.book
            JOIN FETCH r.member
            LEFT JOIN FETCH r.copy
            WHERE r.member.id = :memberId
              AND (:statuses IS NULL OR r.status IN :statuses)
            ORDER BY r.createdAt DESC, r.id DESC
            """)
    List<Reservation> findMine(
            @Param("memberId") Long memberId,
            @Param("statuses") Collection<ReservationStatus> statuses);

    @Query(
            value = """
            SELECT r FROM Reservation r
            JOIN FETCH r.book
            JOIN FETCH r.member
            LEFT JOIN FETCH r.copy
            WHERE (:bookId IS NULL OR r.book.id = :bookId)
              AND (:memberId IS NULL OR r.member.id = :memberId)
              AND (:statuses IS NULL OR r.status IN :statuses)
            """,
            countQuery = """
            SELECT COUNT(r) FROM Reservation r
            WHERE (:bookId IS NULL OR r.book.id = :bookId)
              AND (:memberId IS NULL OR r.member.id = :memberId)
              AND (:statuses IS NULL OR r.status IN :statuses)
            """)
    Page<Reservation> search(
            @Param("bookId") Long bookId,
            @Param("memberId") Long memberId,
            @Param("statuses") Collection<ReservationStatus> statuses,
            Pageable pageable);
}
