package com.library.circulation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.audit.service.AuditService;
import com.library.catalog.entity.Book;
import com.library.circulation.dto.CheckoutRequest;
import com.library.circulation.dto.LoanResponse;
import com.library.circulation.dto.ReturnRequest;
import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.gateway.DefaultLoanRules;
import com.library.circulation.gateway.FineGateway;
import com.library.circulation.gateway.LoanRules;
import com.library.circulation.gateway.ReservationGateway;
import com.library.circulation.repository.LoanRepository;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private BookCopyRepository bookCopyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReservationGateway reservationGateway;

    @Mock
    private FineGateway fineGateway;

    @Mock
    private AuditService auditService;

    private LoanRules loanRules;
    private LibraryTime libraryTime;
    private LoanService loanService;

    private User member;
    private User staff;
    private Book book;
    private BookCopy copy;

    @BeforeEach
    void setUp() {
        loanRules = new DefaultLoanRules();
        libraryTime = new LibraryTime(
                Clock.fixed(Instant.parse("2026-12-06T07:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh")),
                ZoneId.of("Asia/Ho_Chi_Minh"));
        loanService = new LoanService(
                loanRepository,
                bookCopyRepository,
                userRepository,
                loanRules,
                reservationGateway,
                fineGateway,
                auditService,
                libraryTime);

        member = new User();
        ReflectionTestUtils.setField(member, "id", 10L);
        member.setFullName("Member One");
        member.setRole(Role.MEMBER);
        member.setStatus(UserStatus.ACTIVE);

        staff = new User();
        ReflectionTestUtils.setField(staff, "id", 2L);
        staff.setFullName("Librarian");
        staff.setRole(Role.LIBRARIAN);
        staff.setStatus(UserStatus.ACTIVE);

        book = new Book();
        ReflectionTestUtils.setField(book, "id", 100L);
        book.setTitle("Clean Code");

        copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 50L);
        copy.setBook(book);
        copy.setBarcode("BC-001");
        copy.setStatus(CopyStatus.AVAILABLE);
    }

    @Test
    void checkoutSuccess() {
        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(userRepository.findById(10L)).thenReturn(Optional.of(member));
        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(loanRepository.countByMemberIdAndStatus(10L, LoanStatus.ACTIVE)).thenReturn(0L);
        when(fineGateway.isMemberBlockedByFines(10L)).thenReturn(false);
        when(loanRepository.existsByMemberIdAndCopyBookIdAndStatus(10L, 100L, LoanStatus.ACTIVE))
                .thenReturn(false);
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> {
            Loan l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 1L);
            return l;
        });

        LoanResponse response = loanService.checkout(new CheckoutRequest(10L, "bc-001"), 2L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.status()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.ON_LOAN);
        verify(auditService).record(eq("LOAN_CHECKOUT"), eq("LOAN"), eq(1L), any());
    }

    @Test
    void checkoutRejectsWhenLoanLimitReached() {
        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(userRepository.findById(10L)).thenReturn(Optional.of(member));
        when(loanRepository.countByMemberIdAndStatus(10L, LoanStatus.ACTIVE)).thenReturn(5L);

        assertThatThrownBy(() -> loanService.checkout(new CheckoutRequest(10L, "BC-001"), 2L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Loan limit reached");
    }

    @Test
    void checkoutAllowsOnHoldCopyForHoldingMember() {
        copy.setStatus(CopyStatus.ON_HOLD);
        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(userRepository.findById(10L)).thenReturn(Optional.of(member));
        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(loanRepository.countByMemberIdAndStatus(10L, LoanStatus.ACTIVE)).thenReturn(0L);
        when(fineGateway.isMemberBlockedByFines(10L)).thenReturn(false);
        when(reservationGateway.isCopyHeldForMember(50L, 10L)).thenReturn(true);
        when(loanRepository.existsByMemberIdAndCopyBookIdAndStatus(10L, 100L, LoanStatus.ACTIVE))
                .thenReturn(false);
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanResponse response = loanService.checkout(new CheckoutRequest(10L, "BC-001"), 2L);
        assertThat(response.status()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.ON_LOAN);
    }

    @Test
    void returnOverdueTriggersFineAndAssignsCopyStatus() {
        copy.setStatus(CopyStatus.ON_LOAN);
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", 5L);
        loan.setCopy(copy);
        loan.setMember(member);
        loan.setIssuedBy(staff);
        loan.setCheckoutAt(libraryTime.now().minusDays(20));
        loan.setDueDate(libraryTime.today().minusDays(2));
        loan.setStatus(LoanStatus.ACTIVE);

        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(loanRepository.findByCopyIdAndStatus(50L, LoanStatus.ACTIVE)).thenReturn(Optional.of(loan));
        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));
        when(reservationGateway.assignReturnedCopy(copy)).thenReturn(CopyStatus.ON_HOLD);

        LoanResponse response = loanService.returnCopy(new ReturnRequest("BC-001"), 2L);

        assertThat(response.status()).isEqualTo(LoanStatus.RETURNED);
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.ON_HOLD);
        verify(fineGateway).onOverdueReturn(loan, libraryTime.today());
    }

    @Test
    void renewRejectsWhenPendingReservationsExist() {
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", 7L);
        loan.setCopy(copy);
        loan.setMember(member);
        loan.setIssuedBy(staff);
        loan.setDueDate(libraryTime.today().plusDays(3));
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewCount(0);

        when(loanRepository.findById(7L)).thenReturn(Optional.of(loan));
        when(bookCopyRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(copy));
        when(reservationGateway.hasPendingReservationsForBook(100L)).thenReturn(true);

        assertThatThrownBy(() -> loanService.renew(7L, 10L, Role.MEMBER))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("reserved");
        verify(auditService, never()).record(any(), any(), any(), any());
    }

    @Test
    void renewSuccessExtendsDueDateAndIncrementsCount() {
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", 7L);
        loan.setCopy(copy);
        loan.setMember(member);
        loan.setIssuedBy(staff);
        loan.setDueDate(LocalDate.of(2026, 12, 10));
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewCount(1);

        when(loanRepository.findById(7L)).thenReturn(Optional.of(loan));
        when(bookCopyRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(copy));
        when(reservationGateway.hasPendingReservationsForBook(100L)).thenReturn(false);
        when(fineGateway.isMemberBlockedByFines(10L)).thenReturn(false);

        LoanResponse response = loanService.renew(7L, 10L, Role.MEMBER);

        // BR-12: today (2026-12-06) + 14 days, not the old due date + 14.
        assertThat(response.renewCount()).isEqualTo(2);
        assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 12, 20));
    }

    @Test
    void checkoutTreatsAStaffAccountAsAnUnknownMember() {
        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(userRepository.findById(2L)).thenReturn(Optional.of(staff));

        assertApiError(() -> loanService.checkout(new CheckoutRequest(2L, "BC-001"), 2L),
                HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND");
        verify(loanRepository, never()).save(any());
    }

    @Test
    void checkoutIsRefusedWith403WhenFinesReachTheLimit() {
        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(userRepository.findById(10L)).thenReturn(Optional.of(member));
        when(loanRepository.countByMemberIdAndStatus(10L, LoanStatus.ACTIVE)).thenReturn(0L);
        when(fineGateway.isMemberBlockedByFines(10L)).thenReturn(true);
        when(fineGateway.outstandingBalance(10L)).thenReturn(new BigDecimal("60000.00"));
        when(fineGateway.blockThreshold()).thenReturn(new BigDecimal("50000"));

        assertThatThrownBy(() -> loanService.checkout(new CheckoutRequest(10L, "BC-001"), 2L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getCode()).isEqualTo("FINES_OVER_LIMIT");
                    assertThat(ex.getMessage()).isEqualTo("Unpaid fines (60000) exceed the limit (50000)");
                    assertThat(ex.getParams())
                            .containsEntry("outstanding", new BigDecimal("60000.00"))
                            .containsEntry("limit", new BigDecimal("50000"));
                });
    }

    @Test
    void aCopyHeldForAnotherMemberIsNotAvailable() {
        copy.setStatus(CopyStatus.ON_HOLD);
        when(bookCopyRepository.findByBarcodeForUpdate("BC-001")).thenReturn(Optional.of(copy));
        when(userRepository.findById(10L)).thenReturn(Optional.of(member));
        when(loanRepository.countByMemberIdAndStatus(10L, LoanStatus.ACTIVE)).thenReturn(0L);
        when(fineGateway.isMemberBlockedByFines(10L)).thenReturn(false);
        when(reservationGateway.isCopyHeldForMember(50L, 10L)).thenReturn(false);

        assertApiError(() -> loanService.checkout(new CheckoutRequest(10L, "BC-001"), 2L),
                HttpStatus.CONFLICT, "COPY_NOT_AVAILABLE");
    }

    @Test
    void aMemberCannotRenewSomeoneElsesLoan() {
        Loan loan = activeLoan(LocalDate.of(2026, 12, 10));
        when(loanRepository.findById(7L)).thenReturn(Optional.of(loan));
        when(bookCopyRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(copy));

        assertApiError(() -> loanService.renew(7L, 99L, Role.MEMBER), HttpStatus.FORBIDDEN, "NOT_OWNER");
    }

    @Test
    void renewWithAWaitingHoldAnswersBookReserved() {
        Loan loan = activeLoan(LocalDate.of(2026, 12, 10));
        when(loanRepository.findById(7L)).thenReturn(Optional.of(loan));
        when(bookCopyRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(copy));
        when(reservationGateway.hasPendingReservationsForBook(100L)).thenReturn(true);

        assertApiError(() -> loanService.renew(7L, 10L, Role.MEMBER), HttpStatus.CONFLICT, "BOOK_RESERVED");
    }

    private Loan activeLoan(LocalDate dueDate) {
        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", 7L);
        loan.setCopy(copy);
        loan.setMember(member);
        loan.setIssuedBy(staff);
        loan.setDueDate(dueDate);
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewCount(0);
        return loan;
    }

    private static void assertApiError(ThrowingCallable call, HttpStatus status, String code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(status);
            assertThat(ex.getCode()).isEqualTo(code);
        });
    }
}
