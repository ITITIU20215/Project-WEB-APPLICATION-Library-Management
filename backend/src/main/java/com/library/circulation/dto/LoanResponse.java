package com.library.circulation.dto;

import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record LoanResponse(
        Long id,
        Long copyId,
        String barcode,
        Long bookId,
        String bookTitle,
        Long memberId,
        String memberName,
        Long issuedById,
        Long returnedToId,
        LocalDateTime checkoutAt,
        LocalDate dueDate,
        LocalDateTime returnedAt,
        int renewCount,
        LoanStatus status,
        boolean overdue) {

    public static LoanResponse from(Loan loan, LocalDate today) {
        return new LoanResponse(
                loan.getId(),
                loan.getCopy().getId(),
                loan.getCopy().getBarcode(),
                loan.getCopy().getBook().getId(),
                loan.getCopy().getBook().getTitle(),
                loan.getMember().getId(),
                loan.getMember().getFullName(),
                loan.getIssuedBy().getId(),
                loan.getReturnedTo() != null ? loan.getReturnedTo().getId() : null,
                loan.getCheckoutAt(),
                loan.getDueDate(),
                loan.getReturnedAt(),
                loan.getRenewCount(),
                loan.getStatus(),
                loan.isOverdue(today));
    }
}
