package com.library.fine.dto;

import com.library.fine.entity.FinePayment;
import com.library.fine.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record FinePaymentResponse(
        Long id,
        BigDecimal amount,
        PaymentMethod method,
        LocalDateTime paidAt,
        StaffSummary receivedBy) {

    public record StaffSummary(Long id, String fullName) {}

    public static FinePaymentResponse from(FinePayment p) {
        return new FinePaymentResponse(
                p.getId(),
                p.getAmount(),
                p.getMethod(),
                p.getPaidAt(),
                new StaffSummary(p.getReceivedBy().getId(), p.getReceivedBy().getFullName()));
    }
}
