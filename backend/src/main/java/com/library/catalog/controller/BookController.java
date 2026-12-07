package com.library.catalog.controller;

import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookSummary;
import com.library.catalog.service.CatalogReadService;
import com.library.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F03 books. Reads are public (see {@code PublicEndpoints}); the search is F05's {@code /books/search}. */
@RestController
@RequestMapping("/api/v1/books")
public class BookController {

    private final CatalogReadService readService;

    public BookController(CatalogReadService readService) {
        this.readService = readService;
    }

    /** {@code ?page=&size=&sort=}; {@code sort} is one of id, title, publicationYear, createdAt. */
    @GetMapping
    public PageResponse<BookSummary> list(Pageable pageable) {
        return readService.listBooks(pageable);
    }

    @GetMapping("/{id}")
    public BookDetail get(@PathVariable Long id) {
        return readService.getBook(id);
    }
}
