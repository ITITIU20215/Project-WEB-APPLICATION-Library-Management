package com.library.reservation.event;

/** Published when a reservation transitions to READY so F11 can notify the member after commit. */
public record HoldReadyEvent(Long reservationId) {}
