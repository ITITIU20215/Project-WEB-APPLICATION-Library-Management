package com.library.fine.dto;

import com.library.fine.entity.Fine;
import com.library.fine.entity.FinePayment;
import com.library.fine.entity.FineStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record FineResponse(
        Long id,
        Long loanId,
        int daysOverdue,
        BigDecimal amount,
        BigDecimal paidAmount,
        BigDecimal remainingAmount,
        FineStatus status,
        String waiveReason,
        LocalDateTime createdAt,
        MemberSummary member,
        BookSummary book,
        List<FinePaymentResponse> payments) {

    public record MemberSummary(Long id, String fullName) {}

    public record BookSummary(Long id, String title) {}

    public static FineResponse from(Fine f, boolean withPayments) {
        BigDecimal paid =
                f.getPayments().stream()
                        .map(FinePayment::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = f.getAmount().subtract(paid).max(BigDecimal.ZERO);
        var book = f.getLoan().getCopy().getBook();
        return new FineResponse(
                f.getId(),
                f.getLoan().getId(),
                f.getDaysOverdue(),
                f.getAmount(),
                paid,
                remaining,
                f.getStatus(),
                f.getWaiveReason(),
                f.getCreatedAt(),
                new MemberSummary(f.getMember().getId(), f.getMember().getFullName()),
                new BookSummary(book.getId(), book.getTitle()),
                withPayments
                        ? f.getPayments().stream().map(FinePaymentResponse::from).toList()
                        : null);
    }
}
