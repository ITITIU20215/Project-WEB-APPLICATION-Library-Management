package com.library.reservation.service;

import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.circulation.entity.LoanStatus;
import com.library.circulation.gateway.FineGateway;
import com.library.circulation.gateway.ReservationGateway;
import com.library.circulation.repository.LoanRepository;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.reservation.dto.ReservationResponse;
import com.library.reservation.entity.Reservation;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.repository.ReservationRepository;
import com.library.user.entity.User;
import com.library.user.entity.Role;
import com.library.user.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservationService {

    public static final int MAX_OPEN_HOLDS = 5;
    private static final Set<ReservationStatus> OPEN_STATUSES =
            Set.of(ReservationStatus.PENDING, ReservationStatus.READY);
    private static final Set<CopyStatus> NON_HOLDABLE_COPY_STATUSES =
            Set.of(CopyStatus.WITHDRAWN, CopyStatus.LOST);

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final FineGateway fineGateway;
    private final ReservationGateway reservationGateway;

    @Transactional
    public ReservationResponse placeHold(Long bookId, Long memberId) {
        Book book =
                bookRepository
                        .findById(bookId)
                        .orElseThrow(
                                () -> ApiException.notFound("BOOK_NOT_FOUND", "Book not found"));
        User member =
                userRepository
                        .findById(memberId)
                        .orElseThrow(
                                () -> ApiException.notFound("USER_NOT_FOUND", "User not found"));

        if (fineGateway.isMemberBlockedByFines(member.getId())) {
            throw ApiException.forbidden(
                    "FINES_OVER_LIMIT", "Member is blocked due to unpaid fines");
        }

        if (bookCopyRepository.existsByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE)) {
            throw ApiException.conflict(
                    "HOLD_COPY_AVAILABLE",
                    "This book has an available copy; a hold is not needed");
        }

        if (!bookCopyRepository.existsByBookIdAndStatusNotIn(
                book.getId(), NON_HOLDABLE_COPY_STATUSES)) {
            throw ApiException.conflict("HOLD_NO_COPIES", "This book has no copies to hold");
        }

        if (reservationRepository.existsByMemberIdAndBookIdAndStatusIn(
                member.getId(), book.getId(), OPEN_STATUSES)) {
            throw ApiException.conflict("HOLD_EXISTS", "You already have a hold on this book");
        }

        if (loanRepository.existsByMemberIdAndCopyBookIdAndStatus(
                member.getId(), book.getId(), LoanStatus.ACTIVE)) {
            throw ApiException.conflict("HOLD_ON_LOAN", "You already have this book on loan");
        }

        long openCount =
                reservationRepository.countByMemberIdAndStatusIn(member.getId(), OPEN_STATUSES);
        if (openCount >= MAX_OPEN_HOLDS) {
            throw ApiException.conflict(
                    "HOLD_LIMIT_REACHED",
                    "Hold limit reached (" + MAX_OPEN_HOLDS + ")",
                    Map.of("limit", MAX_OPEN_HOLDS));
        }

        Reservation reservation = new Reservation();
        reservation.setBook(book);
        reservation.setMember(member);
        reservation.setStatus(ReservationStatus.PENDING);

        try {
            reservation = reservationRepository.saveAndFlush(reservation);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("HOLD_EXISTS", "You already have a hold on this book");
        }

        return toResponse(reservation);
    }

    @Transactional
    public void cancelHold(Long reservationId, Long actorId, Role actorRole) {
        Reservation reservation =
                reservationRepository
                        .findById(reservationId)
                        .orElseThrow(
                                () ->
                                        ApiException.notFound(
                                                "HOLD_NOT_FOUND", "Reservation not found"));

        if (actorRole == Role.MEMBER && !reservation.getMember().getId().equals(actorId)) {
            throw ApiException.forbidden("NOT_OWNER", "Not your hold");
        }

        if (!OPEN_STATUSES.contains(reservation.getStatus())) {
            throw ApiException.conflict(
                    "HOLD_NOT_OPEN", "This hold can no longer be cancelled");
        }

        boolean wasReady = reservation.getStatus() == ReservationStatus.READY;
        BookCopy heldCopy = reservation.getCopy();
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(reservation);

        if (wasReady && heldCopy != null) {
            CopyStatus nextStatus = reservationGateway.assignReturnedCopy(heldCopy);
            heldCopy.setStatus(nextStatus);
            bookCopyRepository.save(heldCopy);
        }
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> myReservations(
            Long memberId, Set<ReservationStatus> statuses) {
        Set<ReservationStatus> filter = (statuses == null || statuses.isEmpty()) ? null : statuses;
        return reservationRepository.findMine(memberId, filter).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ReservationResponse> search(
            Long bookId, Long memberId, Set<ReservationStatus> statuses, Pageable pageable) {
        Set<ReservationStatus> filter = (statuses == null || statuses.isEmpty()) ? null : statuses;
        Pageable sorted =
                pageable.getSort().isSorted()
                        ? pageable
                        : PageRequest.of(
                                pageable.getPageNumber(),
                                pageable.getPageSize(),
                                Sort.by(
                                        Sort.Order.desc("createdAt"),
                                        Sort.Order.desc("id")));
        Page<ReservationResponse> page =
                reservationRepository
                        .search(bookId, memberId, filter, sorted)
                        .map(this::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> bookQueue(Long bookId) {
        if (!bookRepository.existsById(bookId)) {
            throw ApiException.notFound("BOOK_NOT_FOUND", "Book not found");
        }
        return reservationRepository
                .findByBookIdAndStatusInOrderByCreatedAtAscIdAsc(bookId, OPEN_STATUSES)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private ReservationResponse toResponse(Reservation r) {
        Integer position = null;
        if (r.getStatus() == ReservationStatus.PENDING) {
            long ahead =
                    reservationRepository.countPendingAhead(
                            r.getBook().getId(), r.getCreatedAt(), r.getId());
            position = (int) ahead + 1;
        }
        return ReservationResponse.from(r, position);
    }
}
