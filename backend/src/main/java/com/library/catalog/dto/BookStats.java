package com.library.catalog.dto;

/**
 * Copy counts, shelf and queue of one book, as {@link BookSummary} and {@link BookDetail} show them. Worked
 * out by {@link com.library.catalog.query.BookStatsQuery}.
 */
public record BookStats(long availableCopies, long totalCopies, String shelfLocation, long waitingCount) {

    /** A book with no copies and nobody waiting. */
    public static final BookStats NONE = new BookStats(0, 0, null, 0);
}
