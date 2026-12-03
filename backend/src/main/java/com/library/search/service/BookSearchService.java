package com.library.search.service;

import com.library.catalog.entity.Book;
import com.library.common.ApiException;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.dto.BookSort;
import com.library.search.query.BookSearchQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The public catalog search (F05). Returns the matching books; the copy counts and ratings shown with
 * each result come from Hà's {@code BookStatsQuery} once it exists.
 */
@Service
@Transactional(readOnly = true)
public class BookSearchService {

    private final BookSearchQuery searchQuery;

    public BookSearchService(BookSearchQuery searchQuery) {
        this.searchQuery = searchQuery;
    }

    /**
     * One page of books matching {@code criteria}, in the order {@code sort} names (see {@link BookSort});
     * the pageable's own sort is ignored.
     *
     * @throws ApiException {@code 400 INVALID_SORT} for an unknown sort, {@code 400 INVALID_YEAR_RANGE}
     *     when {@code yearFrom} is after {@code yearTo}
     */
    public Page<Book> search(BookSearchCriteria criteria, String sort, Pageable pageable) {
        BookSort order = BookSort.parse(sort, criteria.hasKeyword());
        if (criteria.yearFrom() != null && criteria.yearTo() != null && criteria.yearFrom() > criteria.yearTo()) {
            throw ApiException.badRequest("INVALID_YEAR_RANGE", "yearFrom must not be after yearTo");
        }
        return searchQuery.search(criteria, order, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
    }
}
