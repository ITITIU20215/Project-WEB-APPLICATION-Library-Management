package com.library.catalog.dto;

import com.library.common.validation.Isbn;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Body of {@code POST /books} and {@code PUT /books/{id}} (F03), with the messages of the frontend mock.
 * The publication year (1450 to this year) and whether each id exists are checked by the service. Blank
 * optional texts are stored as null.
 */
public record BookRequest(
        @Isbn String isbn,
        @NotBlank(message = TITLE) @Size(max = 255, message = TITLE) String title,
        @Size(max = 255, message = "size must be at most 255") String subtitle,
        Long publisherId,
        Integer publicationYear,
        @Size(max = 10, message = "size must be at most 10") String language,
        @Positive(message = "must be a positive number") Integer pages,
        @Size(max = 5000, message = "size must be at most 5000") String description,
        @Size(max = 500, message = "size must be at most 500")
        @Pattern(regexp = "^(https?://\\S+|\\s*)$", flags = Pattern.Flag.CASE_INSENSITIVE,
                message = "must start with http:// or https://") String coverUrl,
        @NotEmpty(message = "must not be empty") List<Long> authorIds,
        @NotEmpty(message = "must not be empty") List<Long> categoryIds) {

    private static final String TITLE = "must not be blank (max 255)";

    /** {@code text} trimmed, or null when it is missing or blank. */
    public static String trimToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
