package com.library.fine.controller;

import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.fine.dto.FinePaymentResponse;
import com.library.fine.dto.FineResponse;
import com.library.fine.dto.FineSummaryResponse;
import com.library.fine.dto.MyFinesResponse;
import com.library.fine.dto.RecordPaymentRequest;
import com.library.fine.dto.WaiveFineRequest;
import com.library.fine.entity.FineStatus;
import com.library.fine.entity.PaymentMethod;
import com.library.fine.service.FineService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FineController {

    private final FineService fineService;

    @GetMapping("/me/fines")
    @PreAuthorize("hasRole('MEMBER')")
    public MyFinesResponse myFines(
            @AuthenticationPrincipal CurrentUser principal,
            @RequestParam(required = false) FineStatus status) {
        return fineService.myFines(principal.id(), status);
    }

    @GetMapping("/fines")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<FineResponse> listFines(
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) FineStatus status,
            Pageable pageable) {
        return fineService.search(memberId, status, pageable);
    }

    @GetMapping("/fines/{id}")
    @PreAuthorize("isAuthenticated()")
    public FineResponse getFine(
            @AuthenticationPrincipal CurrentUser principal, @PathVariable Long id) {
        return fineService.getFine(id, principal.id(), principal.role());
    }

    @GetMapping("/users/{id}/fines/summary")
    @PreAuthorize("isAuthenticated()")
    public FineSummaryResponse summary(
            @AuthenticationPrincipal CurrentUser principal, @PathVariable Long id) {
        return fineService.summary(id, principal.id(), principal.role());
    }

    @PostMapping("/fines/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PaymentWithFineResponse recordPayment(
            @AuthenticationPrincipal CurrentUser principal,
            @PathVariable Long id,
            @Valid @RequestBody RecordPaymentRequest request) {
        var result =
                fineService.recordPayment(
                        id, request.amount(), request.method(), principal.id());
        var p = result.payment();
        return new PaymentWithFineResponse(
                p.id(), p.amount(), p.method(), p.paidAt(), p.receivedBy(), result.fine());
    }

    @PostMapping("/fines/{id}/waive")
    @PreAuthorize("hasRole('ADMIN')")
    public FineResponse waiveFine(
            @AuthenticationPrincipal CurrentUser principal,
            @PathVariable Long id,
            @Valid @RequestBody WaiveFineRequest request) {
        return fineService.waiveFine(id, request.reason(), principal.id());
    }

    public record PaymentWithFineResponse(
            Long id,
            BigDecimal amount,
            PaymentMethod method,
            LocalDateTime paidAt,
            FinePaymentResponse.StaffSummary receivedBy,
            FineResponse fine) {}
}
