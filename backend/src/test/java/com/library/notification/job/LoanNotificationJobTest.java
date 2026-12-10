package com.library.notification.job;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.catalog.entity.Book;
import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.repository.LoanRepository;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.notification.entity.Notification;
import com.library.notification.entity.NotificationType;
import com.library.notification.repository.NotificationRepository;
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
class LoanNotificationJobTest {

    @Mock private LoanRepository loanRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private LibraryTime libraryTime;

    @InjectMocks private LoanNotificationJob job;

    @Test
    void sendLoanReminders_createsDueSoonAndOverdueWithoutDuplicates() {
        LocalDate today = LocalDate.of(2026, 12, 11);
        when(libraryTime.today()).thenReturn(today);

        User member = new User();
        ReflectionTestUtils.setField(member, "id", 1L);
        Book book = new Book();
        book.setTitle("Clean Code");
        BookCopy copy = new BookCopy();
        copy.setBook(book);

        Loan dueSoonLoan = new Loan();
        ReflectionTestUtils.setField(dueSoonLoan, "id", 10L);
        dueSoonLoan.setMember(member);
        dueSoonLoan.setCopy(copy);
        dueSoonLoan.setDueDate(today.plusDays(2));

        Loan overdueLoan = new Loan();
        ReflectionTestUtils.setField(overdueLoan, "id", 20L);
        overdueLoan.setMember(member);
        overdueLoan.setCopy(copy);
        overdueLoan.setDueDate(today.minusDays(1));

        when(loanRepository.findByStatusAndDueDateBetween(
                        LoanStatus.ACTIVE, today, today.plusDays(2)))
                .thenReturn(List.of(dueSoonLoan));
        when(loanRepository.findByStatusAndDueDateBefore(LoanStatus.ACTIVE, today))
                .thenReturn(List.of(overdueLoan));
        when(notificationRepository.existsByLoanIdAndType(10L, NotificationType.DUE_SOON))
                .thenReturn(false)
                .thenReturn(true);
        when(notificationRepository.existsByLoanIdAndType(20L, NotificationType.OVERDUE))
                .thenReturn(false)
                .thenReturn(true);

        job.sendLoanReminders();
        job.sendLoanReminders();

        verify(notificationRepository, times(2)).save(any(Notification.class));
    }
}
