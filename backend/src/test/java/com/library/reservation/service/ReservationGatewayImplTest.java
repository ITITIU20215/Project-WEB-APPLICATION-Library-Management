package com.library.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.catalog.entity.Book;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.event.HoldReadyEvent;
import com.library.reservation.repository.ReservationRepository;
import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReservationGatewayImplTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private SettingRepository settingRepository;
    @Mock private LibraryTime libraryTime;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private ReservationGatewayImpl gateway;

    @Test
    void assignReturnedCopy_returnsAvailableWhenQueueEmpty() {
        Book book = new Book();
        ReflectionTestUtils.setField(book, "id", 1L);
        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 2L);
        copy.setBook(book);

        when(reservationRepository.findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                        1L, ReservationStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThat(gateway.assignReturnedCopy(copy)).isEqualTo(CopyStatus.AVAILABLE);
    }

    @Test
    void assignReturnedCopy_marksReadyAndPublishesEvent() {
        Book book = new Book();
        ReflectionTestUtils.setField(book, "id", 1L);
        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 2L);
        copy.setBook(book);

        Reservation pending = new Reservation();
        ReflectionTestUtils.setField(pending, "id", 99L);
        pending.setBook(book);
        pending.setStatus(ReservationStatus.PENDING);

        Setting setting = new Setting();
        setting.setSettingValue("3");

        when(reservationRepository.findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                        1L, ReservationStatus.PENDING))
                .thenReturn(Optional.of(pending));
        when(settingRepository.findById("hold.pickup.days")).thenReturn(Optional.of(setting));
        when(libraryTime.now()).thenReturn(LocalDateTime.of(2026, 12, 7, 10, 0));
        when(libraryTime.today()).thenReturn(LocalDate.of(2026, 12, 7));

        CopyStatus status = gateway.assignReturnedCopy(copy);

        assertThat(status).isEqualTo(CopyStatus.ON_HOLD);
        assertThat(pending.getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(pending.getCopy()).isEqualTo(copy);
        assertThat(pending.getExpiresAt()).isEqualTo(LocalDate.of(2026, 12, 10));
        verify(eventPublisher).publishEvent(any(HoldReadyEvent.class));
    }
}
