package com.library.catalog.controller;

import com.library.catalog.dto.BookDetail;
import com.library.catalog.dto.BookRequest;
import com.library.catalog.dto.BookSummary;
import com.library.catalog.service.BookWriteService;
import com.library.catalog.service.CatalogReadService;
import com.library.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * F03 books. Reads are public (see {@code PublicEndpoints}); writes are for staff. The search is F05's
 * {@code /books/search}.
 */
@RestController
@RequestMapping("/api/v1/books")
public class BookController {

    private static final String STAFF = "hasAnyRole('LIBRARIAN', 'ADMIN')";

    private final CatalogReadService readService;
    private final BookWriteService writeService;

    public BookController(CatalogReadService readService, BookWriteService writeService) {
        this.readService = readService;
        this.writeService = writeService;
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

    @PostMapping
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.CREATED)
    public BookDetail create(@Valid @RequestBody BookRequest request) {
        return writeService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(STAFF)
    public BookDetail update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return writeService.update(id, request);
    }

    /** Only a book without copies (F03 BR-3). */
    @DeleteMapping("/{id}")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        writeService.delete(id);
    }
}
