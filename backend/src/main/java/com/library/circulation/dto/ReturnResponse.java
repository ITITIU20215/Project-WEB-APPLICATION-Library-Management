package com.library.circulation.dto;

import com.library.reservation.entity.Reservation;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Result of a return. {@code fine} is set when the loan was late; {@code reservation} when the copy
 * now waits on the hold shelf for the next member in the queue.
 */
public record ReturnResponse(LoanResponse loan, FineSummary fine, HeldFor reservation) {

    public ReturnResponse(LoanResponse loan) {
        this(loan, null, null);
    }

    public record FineSummary(Long id, int daysOverdue, BigDecimal amount) {}

    public record HeldFor(Long id, HeldMember member, LocalDate expiresAt) {

        public static HeldFor from(Reservation hold) {
            var member = hold.getMember();
            return new HeldFor(
                    hold.getId(),
                    new HeldMember(member.getId(), member.getFullName()),
                    hold.getExpiresAt());
        }
    }

    public record HeldMember(Long id, String fullName) {}
}
