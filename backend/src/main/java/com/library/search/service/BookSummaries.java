package com.library.search.service;

import com.library.catalog.entity.Book;
import com.library.review.dto.BookRating;
import com.library.review.query.BookRatingQuery;
import com.library.search.dto.BookStats;
import com.library.search.dto.BookSummary;
import com.library.search.query.SearchSummaryQuery;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns a list of books into {@link BookSummary} rows with their copy counts, shelf, queue and rating, in a
 * fixed number of queries whatever the list size. Used by the search (F05) and the wishlist (F12). The
 * counts come from {@link SearchSummaryQuery} until Hà's {@code BookStatsQuery} (R-01) replaces it.
 */
@Component
@Transactional(readOnly = true)
public class BookSummaries {

    private final SearchSummaryQuery summaryQuery;
    private final BookRatingQuery ratingQuery;

    public BookSummaries(SearchSummaryQuery summaryQuery, BookRatingQuery ratingQuery) {
        this.summaryQuery = summaryQuery;
        this.ratingQuery = ratingQuery;
    }

    /** One summary per book, in the same order. */
    public List<BookSummary> of(List<Book> books) {
        List<Long> ids = books.stream().map(Book::getId).toList();
        Map<Long, BookStats> stats = summaryQuery.statsOf(ids);
        Map<Long, List<String>> authors = summaryQuery.authorNamesOf(ids);
        Map<Long, Long> categories = summaryQuery.firstCategoryOf(ids);
        Map<Long, BookRating> ratings = ratingQuery.forBooks(ids);
        return books.stream().map(book -> {
            Long id = book.getId();
            BookStats s = stats.getOrDefault(id, BookStats.NONE);
            BookRating r = ratings.getOrDefault(id, BookRating.NONE);
            Short year = book.getPublicationYear();
            return new BookSummary(id, book.getIsbn(), book.getTitle(), authors.getOrDefault(id, List.of()),
                    book.getCoverUrl(), categories.get(id), book.getLanguage(),
                    year == null ? null : year.intValue(), s.availableCopies(), s.totalCopies(),
                    s.shelfLocation(), s.waitingCount(), r.averageRating(), r.reviewCount());
        }).toList();
    }
}
