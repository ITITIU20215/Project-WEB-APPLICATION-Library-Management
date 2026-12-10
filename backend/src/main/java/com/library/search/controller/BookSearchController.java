package com.library.search.controller;

import com.library.catalog.dto.BookSummary;
import com.library.common.PageResponse;
import com.library.search.dto.BookSearchCriteria;
import com.library.search.service.BookSearchService;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F05: the public catalog search; no token needed (see {@code PublicEndpoints}). */
@RestController
@RequestMapping("/api/v1/books/search")
public class BookSearchController {

    private final BookSearchService searchService;

    public BookSearchController(BookSearchService searchService) {
        this.searchService = searchService;
    }

    /**
     * {@code available=true} keeps only books with an {@code AVAILABLE} copy; {@code availableOnly=true}
     * is accepted too, as in the frontend mock. {@code size} defaults to 20 and is capped at 100.
     */
    @GetMapping
    public PageResponse<BookSummary> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long authorId,
            @RequestParam(required = false) String language,
            @RequestParam(defaultValue = "false") boolean available,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(required = false) String sort,
            Pageable pageable) {
        BookSearchCriteria criteria = new BookSearchCriteria(q, categoryId, authorId, language,
                available || availableOnly, yearFrom, yearTo);
        return searchService.search(criteria, sort, pageable);
    }
}
