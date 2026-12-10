package com.library.user.dto;

import com.library.user.entity.Role;
import com.library.user.entity.UserStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * {@code GET /users/{id}} (F02): {@link UserResponse} plus the member's counts, as the mock's
 * {@code toUserDetail}.
 *
 * @param activeLoanCount loans not yet returned
 * @param pendingReservationCount holds still waiting for a copy
 * @param outstandingFines what the member still owes on {@code UNPAID} fines
 */
public record UserDetailResponse(Long id, String email, String fullName, String phone, Role role,
        UserStatus status, boolean mustChangePassword, Instant createdAt, long activeLoanCount,
        long pendingReservationCount, BigDecimal outstandingFines) {

    public static UserDetailResponse of(UserResponse user, UserStats stats) {
        return new UserDetailResponse(user.id(), user.email(), user.fullName(), user.phone(), user.role(),
                user.status(), user.mustChangePassword(), user.createdAt(), stats.activeLoanCount(),
                stats.pendingReservationCount(), stats.outstandingFines());
    }
}
