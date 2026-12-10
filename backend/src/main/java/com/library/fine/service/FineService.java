package com.library.fine.service;

import com.library.audit.service.AuditService;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import com.library.common.ValidationException;
import com.library.fine.dto.FinePaymentResponse;
import com.library.fine.dto.FineResponse;
import com.library.fine.dto.FineSummaryResponse;
import com.library.fine.dto.MyFinesResponse;
import com.library.fine.entity.Fine;
import com.library.fine.entity.FinePayment;
import com.library.fine.entity.FineStatus;
import com.library.fine.entity.PaymentMethod;
import com.library.fine.repository.FinePaymentRepository;
import com.library.fine.repository.FineRepository;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FineService {

    private final FineRepository fineRepository;
    private final FinePaymentRepository finePaymentRepository;
    private final FineGatewayImpl fineGateway;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final LibraryTime libraryTime;

    @Transactional(readOnly = true)
    public MyFinesResponse myFines(Long memberId, FineStatus status) {
        BigDecimal balance = fineGateway.outstandingBalance(memberId);
        boolean blocked = balance.compareTo(fineGateway.blockThreshold()) >= 0;
        List<FineResponse> fines =
                fineRepository.findByMemberId(memberId, status).stream()
                        .map(f -> FineResponse.from(f, true))
                        .toList();
        return new MyFinesResponse(balance, blocked, fines);
    }

    @Transactional(readOnly = true)
    public PageResponse<FineResponse> search(
            Long memberId, FineStatus status, Pageable pageable) {
        Pageable sorted =
                pageable.getSort().isSorted()
                        ? pageable
                        : PageRequest.of(
                                pageable.getPageNumber(),
                                pageable.getPageSize(),
                                Sort.by(
                                        Sort.Order.desc("createdAt"),
                                        Sort.Order.desc("id")));
        Page<FineResponse> page =
                fineRepository.search(memberId, status, sorted).map(f -> FineResponse.from(f, false));
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public FineResponse getFine(Long fineId, Long actorId, Role actorRole) {
        Fine fine =
                fineRepository
                        .findById(fineId)
                        .orElseThrow(
                                () -> ApiException.notFound("FINE_NOT_FOUND", "Fine not found"));
        if (actorRole == Role.MEMBER && !fine.getMember().getId().equals(actorId)) {
            throw ApiException.forbidden("NOT_OWNER", "Not your fine");
        }
        return FineResponse.from(fine, true);
    }

    @Transactional(readOnly = true)
    public FineSummaryResponse summary(Long userId, Long actorId, Role actorRole) {
        if (actorRole == Role.MEMBER && !userId.equals(actorId)) {
            throw ApiException.forbidden("NOT_OWNER", "Not your fine summary");
        }
        BigDecimal balance = fineGateway.outstandingBalance(userId);
        BigDecimal threshold = fineGateway.blockThreshold();
        return new FineSummaryResponse(balance, threshold, balance.compareTo(threshold) >= 0);
    }

    @Transactional
    public RecordPaymentResult recordPayment(
            Long fineId, BigDecimal amount, PaymentMethod method, Long staffId) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw ValidationException.of("amount", "must be greater than 0");
        }
        Fine fine =
                fineRepository
                        .findByIdForUpdate(fineId)
                        .orElseThrow(
                                () -> ApiException.notFound("FINE_NOT_FOUND", "Fine not found"));
        if (fine.getStatus() != FineStatus.UNPAID) {
            throw ApiException.conflict("FINE_NOT_UNPAID", "Fine is already " + fine.getStatus());
        }

        BigDecimal paidSoFar =
                fine.getPayments().stream()
                        .map(FinePayment::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = fine.getAmount().subtract(paidSoFar);
        if (amount.compareTo(remaining) > 0) {
            throw ApiException.badRequest(
                    "PAYMENT_EXCEEDS_BALANCE",
                    "Payment exceeds the outstanding amount (" + remaining.stripTrailingZeros().toPlainString() + ")",
                    Map.of("outstanding", remaining));
        }

        User staff =
                userRepository
                        .findById(staffId)
                        .orElseThrow(
                                () -> ApiException.notFound("USER_NOT_FOUND", "Staff not found"));

        FinePayment payment = new FinePayment();
        payment.setFine(fine);
        payment.setAmount(amount);
        payment.setMethod(method);
        payment.setReceivedBy(staff);
        payment.setPaidAt(libraryTime.now());
        payment = finePaymentRepository.save(payment);
        fine.getPayments().add(payment);

        if (amount.compareTo(remaining) == 0) {
            fine.setStatus(FineStatus.PAID);
        }
        fineRepository.save(fine);

        auditService.record(
                "FINE_PAYMENT",
                "FINE",
                fine.getId(),
                Map.of(
                        "paymentId", payment.getId(),
                        "amount", amount,
                        "method", method.name()));

        return new RecordPaymentResult(
                FinePaymentResponse.from(payment), FineResponse.from(fine, true));
    }

    @Transactional
    public FineResponse waiveFine(Long fineId, String reason, Long adminId) {
        if (reason == null || reason.isBlank()) {
            throw ValidationException.of("reason", "must not be blank");
        }
        Fine fine =
                fineRepository
                        .findByIdForUpdate(fineId)
                        .orElseThrow(
                                () -> ApiException.notFound("FINE_NOT_FOUND", "Fine not found"));
        if (fine.getStatus() != FineStatus.UNPAID) {
            throw ApiException.conflict("FINE_NOT_UNPAID", "Fine is already " + fine.getStatus());
        }
        User admin =
                userRepository
                        .findById(adminId)
                        .orElseThrow(
                                () -> ApiException.notFound("USER_NOT_FOUND", "Admin not found"));

        fine.setStatus(FineStatus.WAIVED);
        fine.setWaivedBy(admin);
        fine.setWaiveReason(reason.trim());
        fineRepository.save(fine);

        auditService.record(
                "FINE_WAIVED",
                "FINE",
                fine.getId(),
                Map.of("reason", fine.getWaiveReason()));

        return FineResponse.from(fine, true);
    }

    public record RecordPaymentResult(FinePaymentResponse payment, FineResponse fine) {}
}
