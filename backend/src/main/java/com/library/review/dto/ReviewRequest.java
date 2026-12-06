package com.library.review.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.Range;

/** Body of {@code POST /books/{bookId}/reviews} and {@code PUT /reviews/{id}}. A blank comment is stored as null. */
public record ReviewRequest(
        @NotNull(message = "must be between 1 and 5") @Range(min = 1, max = 5) Integer rating,
        @Size(max = 2000, message = "size must be at most 2000") String comment) {

    /** The comment to store: null when missing or blank. */
    public String commentOrNull() {
        return comment == null || comment.isBlank() ? null : comment;
    }
}
