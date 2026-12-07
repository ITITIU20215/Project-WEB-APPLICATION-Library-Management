package com.library.reservation.job;

import com.library.audit.service.AuditService;
import com.library.circulation.gateway.ReservationGateway;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.repository.ReservationRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class HoldExpiryJob {

    private final ReservationRepository reservationRepository;
    private final BookCopyRepository bookCopyRepository;
    private final ReservationGateway reservationGateway;
    private final AuditService auditService;
    private final LibraryTime libraryTime;

    @Scheduled(cron = "0 5 0 * * *", zone = "${app.timezone:Asia/Ho_Chi_Minh}")
    @Transactional
    public void expireOverdueHolds() {
        LocalDate today = libraryTime.today();
        List<Reservation> expired =
                reservationRepository.findByStatusAndExpiresAtBefore(
                        ReservationStatus.READY, today);

        for (Reservation reservation : expired) {
            reservation.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(reservation);

            auditService.record(
                    "HOLD_EXPIRED",
                    "RESERVATION",
                    reservation.getId(),
                    Map.of(
                            "bookId", reservation.getBook().getId(),
                            "memberId", reservation.getMember().getId()));

            BookCopy copy = reservation.getCopy();
            if (copy != null) {
                CopyStatus nextStatus = reservationGateway.assignReturnedCopy(copy);
                copy.setStatus(nextStatus);
                bookCopyRepository.save(copy);
            }
        }
    }
}
