package com.library.circulation.dto;

import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record LoanResponse(
        Long id,
        BookSummary book,
        CopySummary copy,
        MemberSummary member,
        Long issuedById,
        Long returnedToId,
        LocalDateTime checkoutAt,
        LocalDate dueDate,
        LocalDateTime returnedAt,
        int renewCount,
        LoanStatus status,
        boolean overdue,
        int daysOverdue,
        boolean canRenew) {

    public record BookSummary(Long id, String title) {}

    public record CopySummary(Long id, String barcode) {}

    public record MemberSummary(Long id, String fullName, String email) {}

    public static LoanResponse from(Loan loan, LocalDate today) {
        return from(
                loan,
                today,
                loan.getStatus() == LoanStatus.ACTIVE && !loan.isOverdue(today));
    }

    public static LoanResponse from(Loan loan, LocalDate today, boolean canRenew) {
        var copy = loan.getCopy();
        var book = copy.getBook();
        var member = loan.getMember();
        return new LoanResponse(
                loan.getId(),
                new BookSummary(book.getId(), book.getTitle()),
                new CopySummary(copy.getId(), copy.getBarcode()),
                new MemberSummary(member.getId(), member.getFullName(), member.getEmail()),
                loan.getIssuedBy().getId(),
                loan.getReturnedTo() != null ? loan.getReturnedTo().getId() : null,
                loan.getCheckoutAt(),
                loan.getDueDate(),
                loan.getReturnedAt(),
                loan.getRenewCount(),
                loan.getStatus(),
                loan.isOverdue(today),
                loan.daysOverdue(today),
                canRenew);
    }
}
