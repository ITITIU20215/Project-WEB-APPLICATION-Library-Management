package com.library.search.dto;

/**
 * Copy counts, shelf and queue of one book, as {@link BookSummary} shows them.
 *
 * <p>Temporary, like {@link com.library.search.query.SearchSummaryQuery}: Hà's {@code BookStatsQuery}
 * (R-01) replaces both.
 */
public record BookStats(long availableCopies, long totalCopies, String shelfLocation, long waitingCount) {

    /** A book with no copies and nobody waiting. */
    public static final BookStats NONE = new BookStats(0, 0, null, 0);
}
