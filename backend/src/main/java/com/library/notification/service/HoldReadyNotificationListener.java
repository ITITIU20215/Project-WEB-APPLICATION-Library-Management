package com.library.notification.service;

import com.library.notification.entity.Notification;
import com.library.notification.entity.NotificationType;
import com.library.notification.repository.NotificationRepository;
import com.library.reservation.entity.Reservation;
import com.library.reservation.event.HoldReadyEvent;
import com.library.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class HoldReadyNotificationListener {

    private final ReservationRepository reservationRepository;
    private final NotificationRepository notificationRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onHoldReady(HoldReadyEvent event) {
        if (notificationRepository.existsByReservationIdAndType(
                event.reservationId(), NotificationType.HOLD_READY)) {
            return;
        }
        Reservation reservation =
                reservationRepository.findById(event.reservationId()).orElse(null);
        if (reservation == null) {
            return;
        }

        Notification notification = new Notification();
        notification.setUser(reservation.getMember());
        notification.setType(NotificationType.HOLD_READY);
        notification.setReservation(reservation);
        notification.setMessage(
                "Your hold for \""
                        + reservation.getBook().getTitle()
                        + "\" is ready for pickup until "
                        + reservation.getExpiresAt()
                        + ".");
        notificationRepository.save(notification);
    }
}
