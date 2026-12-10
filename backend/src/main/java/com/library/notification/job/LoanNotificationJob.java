package com.library.notification.job;

import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.repository.LoanRepository;
import com.library.common.LibraryTime;
import com.library.notification.entity.Notification;
import com.library.notification.entity.NotificationType;
import com.library.notification.repository.NotificationRepository;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class LoanNotificationJob {

    private final LoanRepository loanRepository;
    private final NotificationRepository notificationRepository;
    private final LibraryTime libraryTime;

    @Scheduled(cron = "0 10 0 * * *", zone = "${app.timezone:Asia/Ho_Chi_Minh}")
    @Transactional
    public void sendLoanReminders() {
        LocalDate today = libraryTime.today();

        List<Loan> dueSoon =
                loanRepository.findByStatusAndDueDateBetween(
                        LoanStatus.ACTIVE, today, today.plusDays(2));
        for (Loan loan : dueSoon) {
            if (!notificationRepository.existsByLoanIdAndType(
                    loan.getId(), NotificationType.DUE_SOON)) {
                Notification n = new Notification();
                n.setUser(loan.getMember());
                n.setType(NotificationType.DUE_SOON);
                n.setLoan(loan);
                n.setMessage(
                        "Your loan for \""
                                + loan.getCopy().getBook().getTitle()
                                + "\" is due on "
                                + loan.getDueDate()
                                + ".");
                notificationRepository.save(n);
            }
        }

        List<Loan> overdue =
                loanRepository.findByStatusAndDueDateBefore(LoanStatus.ACTIVE, today);
        for (Loan loan : overdue) {
            if (!notificationRepository.existsByLoanIdAndType(
                    loan.getId(), NotificationType.OVERDUE)) {
                Notification n = new Notification();
                n.setUser(loan.getMember());
                n.setType(NotificationType.OVERDUE);
                n.setLoan(loan);
                n.setMessage(
                        "Your loan for \""
                                + loan.getCopy().getBook().getTitle()
                                + "\" was due on "
                                + loan.getDueDate()
                                + " and is now overdue.");
                notificationRepository.save(n);
            }
        }
    }
}
