package com.library.reservation.service;

import com.library.circulation.gateway.ReservationGateway;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.event.HoldReadyEvent;
import com.library.reservation.repository.ReservationRepository;
import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservationGatewayImpl implements ReservationGateway {

    private static final String HOLD_PICKUP_DAYS_KEY = "hold.pickup.days";
    private static final int DEFAULT_HOLD_PICKUP_DAYS = 3;

    private final ReservationRepository reservationRepository;
    private final SettingRepository settingRepository;
    private final LibraryTime libraryTime;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public boolean isCopyHeldForMember(Long copyId, Long memberId) {
        return reservationRepository.existsByCopyIdAndMemberIdAndStatus(
                copyId, memberId, ReservationStatus.READY);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPendingReservationsForBook(Long bookId) {
        return reservationRepository.existsByBookIdAndStatus(bookId, ReservationStatus.PENDING);
    }

    @Override
    @Transactional
    public CopyStatus assignReturnedCopy(BookCopy copy) {
        Optional<Reservation> nextOpt =
                reservationRepository.findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                        copy.getBook().getId(), ReservationStatus.PENDING);
        if (nextOpt.isEmpty()) {
            return CopyStatus.AVAILABLE;
        }
        Reservation next = nextOpt.get();
        int pickupDays = resolvePickupDays();
        next.setStatus(ReservationStatus.READY);
        next.setCopy(copy);
        next.setReadyAt(libraryTime.now());
        next.setExpiresAt(libraryTime.today().plusDays(pickupDays));
        reservationRepository.save(next);
        eventPublisher.publishEvent(new HoldReadyEvent(next.getId()));
        return CopyStatus.ON_HOLD;
    }

    @Override
    @Transactional
    public void fulfill(Long copyId, Long memberId) {
        reservationRepository
                .findByCopyIdAndMemberIdAndStatus(copyId, memberId, ReservationStatus.READY)
                .ifPresent(
                        r -> {
                            r.setStatus(ReservationStatus.FULFILLED);
                            reservationRepository.save(r);
                        });
    }

    private int resolvePickupDays() {
        return settingRepository
                .findById(HOLD_PICKUP_DAYS_KEY)
                .map(Setting::getSettingValue)
                .map(
                        v -> {
                            try {
                                return Integer.parseInt(v.trim());
                            } catch (NumberFormatException ex) {
                                return DEFAULT_HOLD_PICKUP_DAYS;
                            }
                        })
                .orElse(DEFAULT_HOLD_PICKUP_DAYS);
    }
}
