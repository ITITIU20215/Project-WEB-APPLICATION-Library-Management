package com.library.circulation.gateway;

import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;

/**
 * Integration point for F07 (Reservations).
 */
public interface ReservationGateway {

    /**
     * Returns {@code true} if {@code copyId} is currently {@code ON_HOLD} specifically for {@code
     * memberId}.
     */
    boolean isCopyHeldForMember(Long copyId, Long memberId);

    /** Returns {@code true} if any member has a pending reservation for {@code bookId}. */
    boolean hasPendingReservationsForBook(Long bookId);

    /**
     * Decides the next status of a returned copy ({@code ON_HOLD} if assigned to a waiting
     * reservation, or {@code AVAILABLE} otherwise).
     */
    CopyStatus assignReturnedCopy(BookCopy copy);

    /** Marks the {@code READY} reservation for {@code (copyId, memberId)} as {@code FULFILLED}. */
    default void fulfill(Long copyId, Long memberId) {}
}
