package com.library.notification.dto;

import com.library.notification.entity.Notification;
import com.library.notification.entity.NotificationType;
import java.time.LocalDateTime;
import java.util.Map;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String message,
        Map<String, Object> params,
        Long loanId,
        Long reservationId,
        boolean read,
        LocalDateTime readAt,
        LocalDateTime createdAt) {

    public static NotificationResponse from(Notification n) {
        Map<String, Object> params = Map.of();
        if (n.getReservation() != null) {
            var r = n.getReservation();
            params =
                    Map.of(
                            "bookTitle", r.getBook().getTitle(),
                            "expiresAt",
                                    r.getExpiresAt() != null ? r.getExpiresAt().toString() : "");
        } else if (n.getLoan() != null) {
            var l = n.getLoan();
            params =
                    Map.of(
                            "bookTitle", l.getCopy().getBook().getTitle(),
                            "dueDate", l.getDueDate() != null ? l.getDueDate().toString() : "");
        }
        return new NotificationResponse(
                n.getId(),
                n.getType(),
                n.getMessage(),
                params,
                n.getLoan() != null ? n.getLoan().getId() : null,
                n.getReservation() != null ? n.getReservation().getId() : null,
                n.getReadAt() != null,
                n.getReadAt(),
                n.getCreatedAt());
    }
}
