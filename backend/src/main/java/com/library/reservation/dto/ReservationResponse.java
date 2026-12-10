package com.library.reservation.dto;

import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ReservationResponse(
        Long id,
        ReservationStatus status,
        Integer queuePosition,
        LocalDateTime createdAt,
        LocalDateTime readyAt,
        LocalDate expiresAt,
        BookSummary book,
        MemberSummary member,
        CopySummary copy) {

    public record BookSummary(Long id, String title) {}

    public record MemberSummary(Long id, String fullName) {}

    public record CopySummary(Long id, String barcode) {}

    public static ReservationResponse from(Reservation r, Integer queuePosition) {
        return new ReservationResponse(
                r.getId(),
                r.getStatus(),
                queuePosition,
                r.getCreatedAt(),
                r.getReadyAt(),
                r.getExpiresAt(),
                new BookSummary(r.getBook().getId(), r.getBook().getTitle()),
                new MemberSummary(r.getMember().getId(), r.getMember().getFullName()),
                r.getCopy() == null
                        ? null
                        : new CopySummary(r.getCopy().getId(), r.getCopy().getBarcode()));
    }
}
