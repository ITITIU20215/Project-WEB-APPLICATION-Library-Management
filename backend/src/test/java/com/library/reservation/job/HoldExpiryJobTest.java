package com.library.reservation.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.audit.service.AuditService;
import com.library.catalog.entity.Book;
import com.library.circulation.gateway.ReservationGateway;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.repository.ReservationRepository;
import com.library.user.entity.User;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class HoldExpiryJobTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private BookCopyRepository bookCopyRepository;
    @Mock private ReservationGateway reservationGateway;
    @Mock private AuditService auditService;
    @Mock private LibraryTime libraryTime;

    @InjectMocks private HoldExpiryJob job;

    @Test
    void expireOverdueHolds_expiresAndReassignsCopy() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        when(libraryTime.today()).thenReturn(today);

        Book book = new Book();
        ReflectionTestUtils.setField(book, "id", 1L);
        User member = new User();
        ReflectionTestUtils.setField(member, "id", 2L);
        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 3L);
        copy.setBook(book);
        copy.setStatus(CopyStatus.ON_HOLD);

        Reservation expired = new Reservation();
        ReflectionTestUtils.setField(expired, "id", 10L);
        expired.setBook(book);
        expired.setMember(member);
        expired.setCopy(copy);
        expired.setStatus(ReservationStatus.READY);
        expired.setExpiresAt(today.minusDays(1));

        when(reservationRepository.findByStatusAndExpiresAtBefore(ReservationStatus.READY, today))
                .thenReturn(List.of(expired));
        when(reservationGateway.assignReturnedCopy(copy)).thenReturn(CopyStatus.ON_HOLD);

        job.expireOverdueHolds();

        assertThat(expired.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.ON_HOLD);
        verify(auditService).record(eq("HOLD_EXPIRED"), eq("RESERVATION"), eq(10L), any());
        verify(bookCopyRepository).save(copy);
    }
}
