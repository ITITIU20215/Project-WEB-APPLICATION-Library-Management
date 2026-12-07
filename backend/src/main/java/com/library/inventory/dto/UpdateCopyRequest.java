package com.library.inventory.dto;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * {@code PUT /copies/{id}}: a blank location clears it; {@code acquiredAt} is changed only when given. The
 * status has its own endpoint.
 */
public record UpdateCopyRequest(
        @Size(max = 50, message = "size must be at most 50") String location,
        LocalDate acquiredAt) {
}
