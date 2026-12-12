package com.library.circulation.controller;

import com.library.circulation.dto.CheckoutRequest;
import com.library.circulation.dto.LoanResponse;
import com.library.circulation.dto.ReturnRequest;
import com.library.circulation.dto.ReturnResponse;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.service.LoanService;
import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.fine.repository.FineRepository;
import com.library.reservation.repository.ReservationRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
public class LoanController {

    private final LoanService loanService;
    private final FineRepository fineRepository;
    private final ReservationRepository reservationRepository;

    @PostMapping("/loans")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public LoanResponse checkout(@Valid @RequestBody CheckoutRequest request) {
        CurrentUser staff = CurrentUser.require();
        return loanService.checkout(request, staff.id());
    }

    @PostMapping("/loans/return")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ReturnResponse returnCopy(@Valid @RequestBody ReturnRequest request) {
        CurrentUser staff = CurrentUser.require();
        LoanResponse loan = loanService.returnCopy(request, staff.id());
        ReturnResponse.FineSummary fine =
                loan.overdue()
                        ? fineRepository
                                .findByLoanId(loan.id())
                                .map(
                                        f ->
                                                new ReturnResponse.FineSummary(
                                                        f.getId(),
                                                        f.getDaysOverdue(),
                                                        f.getAmount()))
                                .orElse(null)
                        : null;
        ReturnResponse.HeldFor heldFor = reservationRepository
                .findReadyWithMemberByCopyId(loan.copy().id())
                .map(ReturnResponse.HeldFor::from)
                .orElse(null);
        return new ReturnResponse(loan, fine, heldFor);
    }

    @PostMapping("/loans/{id}/renew")
    @PreAuthorize("isAuthenticated()")
    public LoanResponse renew(@PathVariable Long id) {
        CurrentUser actor = CurrentUser.require();
        return loanService.renew(id, actor.id(), actor.role());
    }

    @GetMapping("/loans")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<LoanResponse> listLoans(
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) LoanStatus status,
            @RequestParam(required = false) Boolean overdue,
            Pageable pageable) {
        return loanService.listLoans(memberId, status, overdue, pageable);
    }

    @GetMapping("/loans/{id}")
    @PreAuthorize("isAuthenticated()")
    public LoanResponse getLoan(@PathVariable Long id) {
        CurrentUser actor = CurrentUser.require();
        return loanService.getLoan(id, actor.id(), actor.role());
    }

    @GetMapping("/me/loans")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<LoanResponse> getMyLoans(
            @RequestParam(required = false) LoanStatus status, Pageable pageable) {
        CurrentUser member = CurrentUser.require();
        return loanService.getMyLoans(member.id(), status, pageable);
    }
}
