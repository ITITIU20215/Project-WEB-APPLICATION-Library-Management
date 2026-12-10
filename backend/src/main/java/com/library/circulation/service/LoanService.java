package com.library.circulation.service;

import com.library.audit.service.AuditService;
import com.library.circulation.dto.CheckoutRequest;
import com.library.circulation.dto.LoanResponse;
import com.library.circulation.dto.ReturnRequest;
import com.library.circulation.entity.Loan;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.gateway.FineGateway;
import com.library.circulation.gateway.LoanRules;
import com.library.circulation.gateway.ReservationGateway;
import com.library.circulation.repository.LoanRepository;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanService {

    private final LoanRepository loanRepository;
    private final BookCopyRepository bookCopyRepository;
    private final UserRepository userRepository;
    private final LoanRules loanRules;
    private final ReservationGateway reservationGateway;
    private final FineGateway fineGateway;
    private final AuditService auditService;
    private final LibraryTime libraryTime;

    @Transactional
    public LoanResponse checkout(CheckoutRequest request, Long staffId) {
        String barcode = normalizeBarcode(request.barcode());
        BookCopy copy = bookCopyRepository
                .findByBarcodeForUpdate(barcode)
                .orElseThrow(() -> ApiException.notFound("COPY_NOT_FOUND", "Copy not found: " + barcode));

        // Only member accounts borrow; a staff id reads as an unknown member, as in the mock.
        User member = userRepository
                .findById(request.memberId())
                .filter(u -> u.getRole() == Role.MEMBER)
                .orElseThrow(() -> ApiException.notFound(
                        "MEMBER_NOT_FOUND", "Member not found", Map.of("id", request.memberId())));

        if (member.getStatus() != UserStatus.ACTIVE) {
            throw ApiException.conflict("MEMBER_NOT_ACTIVE", "Member account is not active");
        }

        int maxActive = loanRules.maxActiveLoans();
        long activeCount = loanRepository.countByMemberIdAndStatus(member.getId(), LoanStatus.ACTIVE);
        if (activeCount >= maxActive) {
            throw ApiException.conflict(
                    "LOAN_LIMIT_REACHED",
                    "Loan limit reached (" + maxActive + ")",
                    Map.of("limit", maxActive));
        }

        FineGateway.requireNotBlocked(fineGateway, member.getId());

        boolean canBorrowCopy = copy.getStatus() == CopyStatus.AVAILABLE
                || (copy.getStatus() == CopyStatus.ON_HOLD
                        && reservationGateway.isCopyHeldForMember(copy.getId(), member.getId()));
        if (!canBorrowCopy) {
            throw ApiException.conflict(
                    "COPY_NOT_AVAILABLE",
                    "Copy " + copy.getBarcode() + " is not available (" + copy.getStatus() + ")",
                    Map.of("barcode", copy.getBarcode(), "status", copy.getStatus().name()));
        }

        if (loanRepository.existsByMemberIdAndCopyBookIdAndStatus(
                member.getId(), copy.getBook().getId(), LoanStatus.ACTIVE)) {
            throw ApiException.conflict(
                    "DUPLICATE_BOOK_LOAN", "Member already has an active loan for this book");
        }

        User staff = userRepository
                .findById(staffId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Staff user not found"));

        LocalDate today = libraryTime.today();
        LocalDate dueDate = today.plusDays(loanRules.loanPeriodDays());

        boolean wasOnHold = copy.getStatus() == CopyStatus.ON_HOLD;
        copy.setStatus(CopyStatus.ON_LOAN);
        if (wasOnHold) {
            reservationGateway.fulfill(copy.getId(), member.getId());
        }

        Loan loan = new Loan();
        loan.setCopy(copy);
        loan.setMember(member);
        loan.setIssuedBy(staff);
        loan.setCheckoutAt(libraryTime.now());
        loan.setDueDate(dueDate);
        loan.setRenewCount(0);
        loan.setStatus(LoanStatus.ACTIVE);

        Loan saved = loanRepository.save(loan);

        auditService.record(
                "LOAN_CHECKOUT",
                "LOAN",
                saved.getId(),
                Map.of(
                        "memberId", member.getId(),
                        "copyId", copy.getId(),
                        "barcode", copy.getBarcode(),
                        "dueDate", dueDate.toString()));

        return LoanResponse.from(saved, today);
    }

    @Transactional
    public LoanResponse returnCopy(ReturnRequest request, Long staffId) {
        String barcode = normalizeBarcode(request.barcode());
        BookCopy copy = bookCopyRepository
                .findByBarcodeForUpdate(barcode)
                .orElseThrow(() -> ApiException.notFound("COPY_NOT_FOUND", "Copy not found: " + barcode));

        Loan loan = loanRepository
                .findByCopyIdAndStatus(copy.getId(), LoanStatus.ACTIVE)
                .orElseThrow(() -> ApiException.conflict(
                        "NO_ACTIVE_LOAN", "No active loan found for copy: " + barcode));

        User staff = userRepository
                .findById(staffId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Staff user not found"));

        LocalDate today = libraryTime.today();
        boolean overdue = loan.isOverdue(today);

        loan.setStatus(LoanStatus.RETURNED);
        loan.setReturnedAt(libraryTime.now());
        loan.setReturnedTo(staff);

        if (overdue) {
            fineGateway.onOverdueReturn(loan, today);
        }

        CopyStatus nextStatus = reservationGateway.assignReturnedCopy(copy);
        copy.setStatus(nextStatus);

        auditService.record(
                "LOAN_RETURN",
                "LOAN",
                loan.getId(),
                Map.of(
                        "copyId", copy.getId(),
                        "barcode", copy.getBarcode(),
                        "overdue", overdue,
                        "nextCopyStatus", nextStatus.name()));

        return LoanResponse.from(loan, today);
    }

    @Transactional
    public LoanResponse renew(Long loanId, Long actorId, Role actorRole) {
        Loan loan = loanRepository
                .findById(loanId)
                .orElseThrow(() -> ApiException.notFound("LOAN_NOT_FOUND", "Loan not found"));

        BookCopy copy = bookCopyRepository
                .findByIdForUpdate(loan.getCopy().getId())
                .orElseThrow(() -> ApiException.notFound("COPY_NOT_FOUND", "Copy not found"));

        if (actorRole == Role.MEMBER && !loan.getMember().getId().equals(actorId)) {
            throw ApiException.forbidden("NOT_OWNER", "Not your loan");
        }

        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw ApiException.conflict("LOAN_NOT_ACTIVE", "Only active loans can be renewed");
        }

        LocalDate today = libraryTime.today();
        if (loan.isOverdue(today)) {
            throw ApiException.conflict("LOAN_OVERDUE", "Overdue loans cannot be renewed");
        }

        int maxRenewals = loanRules.maxRenewals();
        if (loan.getRenewCount() >= maxRenewals) {
            throw ApiException.conflict(
                    "RENEWAL_LIMIT_REACHED",
                    "Renewal limit reached (" + maxRenewals + ")",
                    Map.of("limit", maxRenewals));
        }

        if (reservationGateway.hasPendingReservationsForBook(copy.getBook().getId())) {
            throw ApiException.conflict(
                    "BOOK_RESERVED", "This book is reserved by another member and cannot be renewed");
        }

        FineGateway.requireNotBlocked(fineGateway, loan.getMember().getId());

        // F06 BR-12: a renewal runs a full loan period from today, not from the old due date.
        LocalDate newDueDate = today.plusDays(loanRules.loanPeriodDays());
        loan.setDueDate(newDueDate);
        loan.setRenewCount(loan.getRenewCount() + 1);

        auditService.record(
                "LOAN_RENEW",
                "LOAN",
                loan.getId(),
                Map.of(
                        "renewCount", loan.getRenewCount(),
                        "newDueDate", newDueDate.toString()));

        return LoanResponse.from(loan, today);
    }

    @Transactional(readOnly = true)
    public PageResponse<LoanResponse> listLoans(
            Long memberId, LoanStatus status, Boolean overdue, Pageable pageable) {
        LocalDate today = libraryTime.today();
        Page<LoanResponse> page = loanRepository
                .findFiltered(memberId, status, overdue, today, pageable)
                .map(loan -> LoanResponse.from(loan, today));
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public LoanResponse getLoan(Long loanId, Long actorId, Role actorRole) {
        Loan loan = loanRepository
                .findById(loanId)
                .orElseThrow(() -> ApiException.notFound("LOAN_NOT_FOUND", "Loan not found"));
        if (actorRole == Role.MEMBER && !loan.getMember().getId().equals(actorId)) {
            throw ApiException.forbidden("NOT_OWNER", "Not your loan");
        }
        return LoanResponse.from(loan, libraryTime.today());
    }

    @Transactional(readOnly = true)
    public PageResponse<LoanResponse> getMyLoans(Long memberId, LoanStatus status, Pageable pageable) {
        LocalDate today = libraryTime.today();
        Page<LoanResponse> page = loanRepository
                .findFiltered(memberId, status, null, today, pageable)
                .map(loan -> LoanResponse.from(loan, today));
        return PageResponse.from(page);
    }

    private static String normalizeBarcode(String barcode) {
        return barcode.trim().toUpperCase(Locale.ROOT);
    }
}
