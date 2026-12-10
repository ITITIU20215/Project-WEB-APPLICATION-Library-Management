package com.library.inventory.dto;

import com.library.inventory.validation.Barcode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code POST /books/{bookId}/copies}: 1 to {@value #MAX_BATCH} copies, accepted or rejected together.
 * Errors on one copy are reported on {@code copies[i].barcode} or {@code copies[i].location}.
 */
public record AddCopiesRequest(
        @NotNull(message = "must have 1 to " + MAX_BATCH + " items")
        @Size(min = 1, max = MAX_BATCH, message = "must have 1 to " + MAX_BATCH + " items")
        List<@NotNull @Valid Item> copies) {

    public static final int MAX_BATCH = 50;

    /** One new copy. A blank location is stored as none; no {@code acquiredAt} means today. */
    public record Item(
            @Barcode String barcode,
            @Size(max = 50, message = "size must be at most 50") String location,
            LocalDate acquiredAt) {
    }
}
