package com.library.circulation.gateway;

import com.library.circulation.entity.Loan;
import java.math.BigDecimal;
import java.time.LocalDate;

public class StubFineGateway implements FineGateway {

    @Override
    public boolean isMemberBlockedByFines(Long memberId) {
        return false;
    }

    @Override
    public BigDecimal outstandingBalance(Long memberId) {
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal blockThreshold() {
        return BigDecimal.ZERO;
    }

    @Override
    public void onOverdueReturn(Loan loan, LocalDate returnDate) {
        // No-op until F08 is implemented.
    }
}
