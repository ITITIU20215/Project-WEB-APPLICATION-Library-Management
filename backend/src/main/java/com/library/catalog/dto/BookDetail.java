package com.library.catalog.dto;

import java.time.Instant;
import java.util.List;

/**
 * One book on its detail page (F03 {@code GET /books/{id}}, and the response of the book writes), with the
 * fields of the frontend mock's {@code toBookDetail}. The computed fields follow {@link BookSummary}.
 *
 * @param categoryId the first category (lowest id), or {@code null}
 * @param publisher {@code null} when the book has none
 */
public record BookDetail(Long id, String isbn, String title, String subtitle, Integer publicationYear,
        String language, Integer pages, String description, String coverUrl, Instant createdAt,
        Instant updatedAt, Long categoryId, List<NamedRef> authors, List<NamedRef> categories,
        NamedRef publisher, long availableCopies, long totalCopies, String shelfLocation, long waitingCount,
        double averageRating, long reviewCount) {
}
