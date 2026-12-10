package com.library.fine.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.audit.service.AuditService;
import com.library.catalog.entity.Book;
import com.library.circulation.entity.Loan;
import com.library.common.ApiException;
import com.library.common.FieldErrorItem;
import com.library.common.LibraryTime;
import com.library.common.ValidationException;
import com.library.fine.entity.Fine;
import com.library.fine.entity.FinePayment;
import com.library.fine.entity.FineStatus;
import com.library.fine.entity.PaymentMethod;
import com.library.fine.repository.FinePaymentRepository;
import com.library.fine.repository.FineRepository;
import com.library.inventory.entity.BookCopy;
import com.library.user.entity.User;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class FineServiceTest {

    @Mock private FineRepository fineRepository;
    @Mock private FinePaymentRepository finePaymentRepository;
    @Mock private FineGatewayImpl fineGateway;
    @Mock private com.library.user.repository.UserRepository userRepository;
    @Mock private AuditService auditService;
    @Mock private LibraryTime libraryTime;

    @InjectMocks private FineService fineService;

    private Fine fine;
    private User staff;

    @BeforeEach
    void setUp() {
        User member = new User();
        ReflectionTestUtils.setField(member, "id", 1L);
        member.setFullName("Member");

        Book book = new Book();
        ReflectionTestUtils.setField(book, "id", 2L);
        book.setTitle("Clean Code");

        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 3L);
        copy.setBook(book);

        Loan loan = new Loan();
        ReflectionTestUtils.setField(loan, "id", 4L);
        loan.setCopy(copy);
        loan.setMember(member);

        fine = new Fine();
        ReflectionTestUtils.setField(fine, "id", 10L);
        fine.setLoan(loan);
        fine.setMember(member);
        fine.setDaysOverdue(4);
        fine.setAmount(new BigDecimal("20000"));
        fine.setStatus(FineStatus.UNPAID);

        staff = new User();
        ReflectionTestUtils.setField(staff, "id", 99L);
        staff.setFullName("Librarian");
    }

    @Test
    void recordPayment_partialThenFullMarksPaid() {
        when(fineRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(fine));
        when(userRepository.findById(99L)).thenReturn(Optional.of(staff));
        when(libraryTime.now()).thenReturn(LocalDateTime.of(2026, 12, 8, 10, 0));
        when(finePaymentRepository.save(any(FinePayment.class)))
                .thenAnswer(
                        inv -> {
                            FinePayment p = inv.getArgument(0);
                            ReflectionTestUtils.setField(p, "id", 100L);
                            return p;
                        });

        var first =
                fineService.recordPayment(
                        10L, new BigDecimal("10000"), PaymentMethod.CASH, 99L);
        assertThat(first.fine().status()).isEqualTo(FineStatus.UNPAID);
        assertThat(first.fine().outstanding()).isEqualByComparingTo("10000");

        var second =
                fineService.recordPayment(
                        10L, new BigDecimal("10000"), PaymentMethod.TRANSFER, 99L);
        assertThat(second.fine().status()).isEqualTo(FineStatus.PAID);
        assertThat(second.fine().outstanding()).isEqualByComparingTo("0");
    }

    @Test
    void recordPayment_rejectsOverpayment() {
        when(fineRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(fine));

        assertThatThrownBy(
                        () ->
                                fineService.recordPayment(
                                        10L, new BigDecimal("25000"), PaymentMethod.CASH, 99L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("PAYMENT_EXCEEDS_BALANCE");
                    assertThat(ex.getMessage()).isEqualTo("Payment exceeds the outstanding amount (20000)");
                    assertThat(ex.getParams()).containsEntry("outstanding", new BigDecimal("20000"));
                });
    }

    @Test
    void recordPayment_rejectsAZeroAmountAsAFieldError() {
        assertThatThrownBy(() -> fineService.recordPayment(10L, BigDecimal.ZERO, PaymentMethod.CASH, 99L))
                .isInstanceOfSatisfying(ValidationException.class, ex -> assertThat(ex.getFieldErrors())
                        .containsExactly(new FieldErrorItem("amount", "must be greater than 0")));
    }

    @Test
    void waiveFine_needsAReason() {
        assertThatThrownBy(() -> fineService.waiveFine(10L, "  ", 99L))
                .isInstanceOfSatisfying(ValidationException.class, ex -> assertThat(ex.getFieldErrors())
                        .containsExactly(new FieldErrorItem("reason", "must not be blank")));
    }

    @Test
    void waiveFine_marksWaivedAndAudits() {
        when(fineRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(fine));
        when(userRepository.findById(99L)).thenReturn(Optional.of(staff));

        var res = fineService.waiveFine(10L, "First-time late return", 99L);

        assertThat(res.status()).isEqualTo(FineStatus.WAIVED);
        assertThat(res.waiveReason()).isEqualTo("First-time late return");
        verify(auditService).record(eq("FINE_WAIVED"), eq("FINE"), eq(10L), any());
    }
}
