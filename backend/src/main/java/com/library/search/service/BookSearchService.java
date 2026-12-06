package com.library.search.service;

import com.library.catalog.entity.Book;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.review.dto.BookRating;
import com.library.review.query.BookRatingQuery;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookSort;
import com.library.search.dto.BookStats;
import com.library.search.dto.BookSummary;
import com.library.search.query.BookSearchQuery;
import com.library.search.query.SearchSummaryQuery;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The public catalog search (F05): the matching books of one page, each with its copy counts, shelf, queue
 * and rating. The counts come from {@link SearchSummaryQuery} until Hà's {@code BookStatsQuery} (R-01)
 * replaces it.
 */
@Service
@Transactional(readOnly = true)
public class BookSearchService {

    private final BookSearchQuery searchQuery;
    private final SearchSummaryQuery summaryQuery;
    private final BookRatingQuery ratingQuery;

    public BookSearchService(BookSearchQuery searchQuery, SearchSummaryQuery summaryQuery,
            BookRatingQuery ratingQuery) {
        this.searchQuery = searchQuery;
        this.summaryQuery = summaryQuery;
        this.ratingQuery = ratingQuery;
    }

    /**
     * One page of books matching {@code criteria}, in the order {@code sort} names (see {@link BookSort});
     * the pageable's own sort is ignored.
     *
     * @throws ApiException {@code 400 INVALID_SORT} for an unknown sort, {@code 400 INVALID_YEAR_RANGE}
     *     when {@code yearFrom} is after {@code yearTo}
     */
    public PageResponse<BookSummary> search(BookSearchCriteria criteria, String sort, Pageable pageable) {
        BookSort order = BookSort.parse(sort, criteria.hasKeyword());
        if (criteria.yearFrom() != null && criteria.yearTo() != null && criteria.yearFrom() > criteria.yearTo()) {
            throw ApiException.badRequest("INVALID_YEAR_RANGE", "yearFrom must not be after yearTo");
        }
        Page<Book> books = searchQuery.search(criteria, order,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        List<Long> ids = books.getContent().stream().map(Book::getId).toList();
        Map<Long, BookStats> stats = summaryQuery.statsOf(ids);
        Map<Long, List<String>> authors = summaryQuery.authorNamesOf(ids);
        Map<Long, Long> categories = summaryQuery.firstCategoryOf(ids);
        Map<Long, BookRating> ratings = ratingQuery.forBooks(ids);
        return PageResponse.from(books.map(book -> {
            Long id = book.getId();
            BookStats s = stats.getOrDefault(id, BookStats.NONE);
            BookRating r = ratings.getOrDefault(id, BookRating.NONE);
            Short year = book.getPublicationYear();
            return new BookSummary(id, book.getIsbn(), book.getTitle(), authors.getOrDefault(id, List.of()),
                    book.getCoverUrl(), categories.get(id), book.getLanguage(),
                    year == null ? null : year.intValue(), s.availableCopies(), s.totalCopies(),
                    s.shelfLocation(), s.waitingCount(), r.averageRating(), r.reviewCount());
        }));
    }
}
