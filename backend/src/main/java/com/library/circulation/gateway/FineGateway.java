package com.library.circulation.gateway;

import com.library.circulation.entity.Loan;
import com.library.common.ApiException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

/**
 * Integration point for F08 (Fines).
 */
public interface FineGateway {

    /** Returns {@code true} if {@code memberId}'s unpaid fines reach or exceed the blocking threshold. */
    boolean isMemberBlockedByFines(Long memberId);

    /** What {@code memberId} still owes on unpaid fines. */
    BigDecimal outstandingBalance(Long memberId);

    /** The {@code fine.block.threshold} setting: owing this much or more blocks checkout, renew and holds. */
    BigDecimal blockThreshold();

    /** Called when an overdue loan is returned so F08 can assess a fine. */
    void onOverdueReturn(Loan loan, LocalDate returnDate);

    /**
     * Throws {@code 403 FINES_OVER_LIMIT} with {@code outstanding} and {@code limit}, as the mock does, if the
     * member owes too much (F06 BR-3, F07 BR-10).
     */
    static void requireNotBlocked(FineGateway fines, Long memberId) {
        if (!fines.isMemberBlockedByFines(memberId)) {
            return;
        }
        BigDecimal outstanding = Objects.requireNonNullElse(fines.outstandingBalance(memberId), BigDecimal.ZERO);
        BigDecimal limit = Objects.requireNonNullElse(fines.blockThreshold(), BigDecimal.ZERO);
        throw ApiException.forbidden(
                "FINES_OVER_LIMIT",
                "Unpaid fines (" + plain(outstanding) + ") exceed the limit (" + plain(limit) + ")",
                Map.of("outstanding", outstanding, "limit", limit));
    }

    private static String plain(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }
}
