package com.library.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.gateway.FineGateway;
import com.library.circulation.gateway.ReservationGateway;
import com.library.circulation.repository.LoanRepository;
import com.library.common.ApiException;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.reservation.dto.ReservationResponse;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.repository.ReservationRepository;
import com.library.user.entity.User;
import com.library.user.entity.Role;
import com.library.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private BookRepository bookRepository;
    @Mock private BookCopyRepository bookCopyRepository;
    @Mock private UserRepository userRepository;
    @Mock private LoanRepository loanRepository;
    @Mock private FineGateway fineGateway;
    @Mock private ReservationGateway reservationGateway;

    @InjectMocks private ReservationService reservationService;

    private Book book;
    private User member;

    @BeforeEach
    void setUp() {
        book = new Book();
        ReflectionTestUtils.setField(book, "id", 10L);
        book.setTitle("Clean Code");

        member = new User();
        ReflectionTestUtils.setField(member, "id", 20L);
        member.setFullName("Nguyen Van A");
        member.setRole(Role.MEMBER);
    }

    @Test
    void placeHold_succeedsWhenAllCopiesOnLoan() {
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(userRepository.findById(20L)).thenReturn(Optional.of(member));
        when(fineGateway.isMemberBlockedByFines(20L)).thenReturn(false);
        when(bookCopyRepository.existsByBookIdAndStatus(10L, CopyStatus.AVAILABLE)).thenReturn(false);
        when(bookCopyRepository.existsByBookIdAndStatusNotIn(10L, Set.of(CopyStatus.WITHDRAWN, CopyStatus.LOST)))
                .thenReturn(true);
        when(reservationRepository.existsByMemberIdAndBookIdAndStatusIn(any(), any(), any()))
                .thenReturn(false);
        when(loanRepository.existsByMemberIdAndCopyBookIdAndStatus(20L, 10L, LoanStatus.ACTIVE))
                .thenReturn(false);
        when(reservationRepository.countByMemberIdAndStatusIn(any(), any())).thenReturn(0L);
        when(reservationRepository.saveAndFlush(any(Reservation.class)))
                .thenAnswer(
                        inv -> {
                            Reservation r = inv.getArgument(0);
                            ReflectionTestUtils.setField(r, "id", 100L);
                            ReflectionTestUtils.setField(r, "createdAt", LocalDateTime.now());
                            return r;
                        });
        when(reservationRepository.countPendingAhead(any(), any(), any())).thenReturn(0L);

        ReservationResponse res = reservationService.placeHold(10L, 20L);

        assertThat(res.id()).isEqualTo(100L);
        assertThat(res.status()).isEqualTo(ReservationStatus.PENDING);
        assertThat(res.queuePosition()).isEqualTo(1);
    }

    @Test
    void placeHold_rejectsWhenAvailableCopyExists() {
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(userRepository.findById(20L)).thenReturn(Optional.of(member));
        when(fineGateway.isMemberBlockedByFines(20L)).thenReturn(false);
        when(bookCopyRepository.existsByBookIdAndStatus(10L, CopyStatus.AVAILABLE)).thenReturn(true);

        assertThatThrownBy(() -> reservationService.placeHold(10L, 20L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("available copy");
    }

    @Test
    void placeHold_rejectsWhenBlockedByFines() {
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(userRepository.findById(20L)).thenReturn(Optional.of(member));
        when(fineGateway.isMemberBlockedByFines(20L)).thenReturn(true);
        when(fineGateway.outstandingBalance(20L)).thenReturn(new BigDecimal("60000"));
        when(fineGateway.blockThreshold()).thenReturn(new BigDecimal("50000"));

        assertThatThrownBy(() -> reservationService.placeHold(10L, 20L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getCode()).isEqualTo("FINES_OVER_LIMIT");
                    assertThat(ex.getParams()).containsEntry("outstanding", new BigDecimal("60000"));
                });
    }

    @Test
    void cancelReadyHold_reassignsCopy() {
        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 5L);
        copy.setStatus(CopyStatus.ON_HOLD);

        Reservation r = new Reservation();
        ReflectionTestUtils.setField(r, "id", 100L);
        r.setMember(member);
        r.setBook(book);
        r.setCopy(copy);
        r.setStatus(ReservationStatus.READY);

        when(reservationRepository.findById(100L)).thenReturn(Optional.of(r));
        when(reservationGateway.assignReturnedCopy(copy)).thenReturn(CopyStatus.AVAILABLE);

        reservationService.cancelHold(100L, 20L, Role.MEMBER);

        assertThat(r.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.AVAILABLE);
        verify(bookCopyRepository).save(copy);
    }
}
