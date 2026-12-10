package com.library.inventory.dto;

/**
 * {@code PATCH /copies/{id}/status}. The status is text so an unknown value is a field error on
 * {@code status}, as in the mock, instead of an unreadable body.
 */
public record CopyStatusRequest(String status) {
}
