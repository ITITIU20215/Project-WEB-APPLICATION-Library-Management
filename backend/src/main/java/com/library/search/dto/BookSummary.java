package com.library.search.dto;

import java.util.List;

/**
 * One search result (F05), with the fields of the frontend mock's {@code BookSummary}
 * ({@code frontend/src/mocks/services/catalog.js}).
 *
 * <p>Temporary: F03's shared {@code BookSummary} comes with Hà's R-01. Once it is merged the search returns
 * that DTO and this record goes away; the JSON stays the same.
 *
 * @param authors author names
 * @param categoryId the book's first category (lowest id), or {@code null}
 * @param availableCopies copies that are {@code AVAILABLE}
 * @param totalCopies every copy except {@code WITHDRAWN} ones
 * @param shelfLocation the shelf of an available copy, else of any copy still in the collection
 * @param waitingCount members with a {@code PENDING} hold on the book
 * @param averageRating rounded to one decimal, 0 without reviews
 */
public record BookSummary(Long id, String isbn, String title, List<String> authors, String coverUrl,
        Long categoryId, String language, Integer publicationYear, long availableCopies, long totalCopies,
        String shelfLocation, long waitingCount, double averageRating, long reviewCount) {
}
