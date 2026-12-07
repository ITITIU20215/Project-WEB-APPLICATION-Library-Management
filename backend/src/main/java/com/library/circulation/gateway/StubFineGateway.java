package com.library.circulation.gateway;

import com.library.circulation.entity.Loan;
import java.time.LocalDate;

public class StubFineGateway implements FineGateway {

    @Override
    public boolean isMemberBlockedByFines(Long memberId) {
        return false;
    }

    @Override
    public void onOverdueReturn(Loan loan, LocalDate returnDate) {
        // No-op until F08 is implemented.
    }
}
