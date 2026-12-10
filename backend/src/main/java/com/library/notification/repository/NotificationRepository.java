package com.library.notification.repository;

import com.library.notification.entity.Notification;
import com.library.notification.entity.NotificationType;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    long countByUserIdAndReadAtIsNull(Long userId);

    boolean existsByLoanIdAndType(Long loanId, NotificationType type);

    boolean existsByReservationIdAndType(Long reservationId, NotificationType type);

    @Query(
            value = """
            SELECT n FROM Notification n
            WHERE n.user.id = :userId
              AND (:unreadOnly = false OR n.readAt IS NULL)
            ORDER BY n.createdAt DESC, n.id DESC
            """,
            countQuery = """
            SELECT COUNT(n) FROM Notification n
            WHERE n.user.id = :userId
              AND (:unreadOnly = false OR n.readAt IS NULL)
            """)
    Page<Notification> findForUser(
            @Param("userId") Long userId,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable);

    @Modifying
    @Query("""
            UPDATE Notification n
            SET n.readAt = :now
            WHERE n.user.id = :userId AND n.readAt IS NULL
            """)
    int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
