package com.library.circulation.gateway;

import com.library.circulation.entity.Loan;
import java.time.LocalDate;

/**
 * Integration point for F08 (Fines).
 */
public interface FineGateway {

    /** Returns {@code true} if {@code memberId}'s unpaid fines reach or exceed the blocking threshold. */
    boolean isMemberBlockedByFines(Long memberId);

    /** Called when an overdue loan is returned so F08 can assess a fine. */
    void onOverdueReturn(Loan loan, LocalDate returnDate);
}
