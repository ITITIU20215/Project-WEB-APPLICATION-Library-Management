package com.library.search.service;

import com.library.catalog.dto.BookSummary;
import com.library.catalog.entity.Book;
import com.library.catalog.service.BookSummaries;
import com.library.common.ApiException;
import com.library.common.PageResponse;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookSort;
import com.library.search.query.BookSearchQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The public catalog search (F05): the matching books of one page, each with its copy counts, shelf, queue
 * and rating (see {@link BookSummaries}).
 */
@Service
@Transactional(readOnly = true)
public class BookSearchService {

    private final BookSearchQuery searchQuery;
    private final BookSummaries summaries;

    public BookSearchService(BookSearchQuery searchQuery, BookSummaries summaries) {
        this.searchQuery = searchQuery;
        this.summaries = summaries;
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
        return PageResponse.from(new PageImpl<>(summaries.of(books.getContent()), books.getPageable(),
                books.getTotalElements()));
    }
}
