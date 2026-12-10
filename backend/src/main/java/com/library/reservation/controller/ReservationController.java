package com.library.reservation.controller;

import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.reservation.dto.PlaceHoldRequest;
import com.library.reservation.dto.ReservationResponse;
import com.library.reservation.entity.ReservationStatus;
import com.library.reservation.service.ReservationService;
import com.library.user.entity.Role;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public ReservationResponse placeHold(
            @AuthenticationPrincipal CurrentUser principal,
            @Valid @RequestBody PlaceHoldRequest request) {
        Long targetMemberId;
        if (principal.role() == Role.MEMBER) {
            targetMemberId = principal.id();
        } else {
            if (request.memberId() == null || request.memberId() <= 0) {
                throw ApiException.badRequest(
                        "VALIDATION_ERROR", "memberId is required when placing a hold as staff");
            }
            targetMemberId = request.memberId();
        }
        return reservationService.placeHold(request.bookId(), targetMemberId);
    }

    @GetMapping("/me/reservations")
    @PreAuthorize("hasRole('MEMBER')")
    public List<ReservationResponse> myReservations(
            @AuthenticationPrincipal CurrentUser principal,
            @RequestParam(required = false) String status) {
        return reservationService.myReservations(principal.id(), parseStatuses(status));
    }

    @DeleteMapping("/reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void cancelHold(
            @AuthenticationPrincipal CurrentUser principal, @PathVariable Long id) {
        reservationService.cancelHold(id, principal.id(), principal.role());
    }

    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<ReservationResponse> listReservations(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) String status,
            Pageable pageable) {
        return reservationService.search(bookId, memberId, parseStatuses(status), pageable);
    }

    @GetMapping("/books/{bookId}/reservations")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public List<ReservationResponse> bookQueue(@PathVariable Long bookId) {
        return reservationService.bookQueue(bookId);
    }

    private Set<ReservationStatus> parseStatuses(String status) {
        if (status == null || status.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(status.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(ReservationStatus::valueOf)
                .collect(Collectors.toSet());
    }
}
