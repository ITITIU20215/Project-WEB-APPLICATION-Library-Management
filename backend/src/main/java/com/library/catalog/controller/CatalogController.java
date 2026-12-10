package com.library.catalog.controller;

import com.library.catalog.dto.AuthorRequest;
import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.CategoryRequest;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.PublisherRequest;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.service.CatalogReadService;
import com.library.catalog.service.CatalogWriteService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * F03 authors, categories and publishers. Reads are public (see {@code PublicEndpoints}); writes are for
 * staff, and a delete is refused while a book refers to the item.
 */
@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private static final String STAFF = "hasAnyRole('LIBRARIAN', 'ADMIN')";

    private final CatalogReadService readService;
    private final CatalogWriteService writeService;

    public CatalogController(CatalogReadService readService, CatalogWriteService writeService) {
        this.readService = readService;
        this.writeService = writeService;
    }

    /** At most 50, whose name contains {@code q}. */
    @GetMapping("/authors")
    public List<AuthorResponse> authors(@RequestParam(required = false) String q) {
        return readService.listAuthors(q);
    }

    @PostMapping("/authors")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.CREATED)
    public AuthorResponse createAuthor(@Valid @RequestBody AuthorRequest request) {
        return writeService.createAuthor(request);
    }

    @PutMapping("/authors/{id}")
    @PreAuthorize(STAFF)
    public AuthorResponse updateAuthor(@PathVariable Long id, @Valid @RequestBody AuthorRequest request) {
        return writeService.updateAuthor(id, request);
    }

    @DeleteMapping("/authors/{id}")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAuthor(@PathVariable Long id) {
        writeService.deleteAuthor(id);
    }

    /** {@code withCounts=true} adds each category's {@code bookCount} (the search filter panel). */
    @GetMapping("/categories")
    public List<CategoryResponse> categories(@RequestParam(defaultValue = "false") boolean withCounts) {
        return readService.listCategories(withCounts);
    }

    @PostMapping("/categories")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
        return writeService.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize(STAFF)
    public CategoryResponse updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return writeService.updateCategory(id, request);
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable Long id) {
        writeService.deleteCategory(id);
    }

    @GetMapping("/publishers")
    public List<PublisherResponse> publishers() {
        return readService.listPublishers();
    }

    @PostMapping("/publishers")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.CREATED)
    public PublisherResponse createPublisher(@Valid @RequestBody PublisherRequest request) {
        return writeService.createPublisher(request);
    }

    @PutMapping("/publishers/{id}")
    @PreAuthorize(STAFF)
    public PublisherResponse updatePublisher(@PathVariable Long id, @Valid @RequestBody PublisherRequest request) {
        return writeService.updatePublisher(id, request);
    }

    @DeleteMapping("/publishers/{id}")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePublisher(@PathVariable Long id) {
        writeService.deletePublisher(id);
    }
}
