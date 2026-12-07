package com.library.catalog.controller;

import com.library.catalog.dto.AuthorResponse;
import com.library.catalog.dto.CategoryResponse;
import com.library.catalog.dto.PublisherResponse;
import com.library.catalog.service.CatalogReadService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F03 authors, categories and publishers. Reads are public (see {@code PublicEndpoints}). */
@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogReadService readService;

    public CatalogController(CatalogReadService readService) {
        this.readService = readService;
    }

    /** At most 50, whose name contains {@code q}. */
    @GetMapping("/authors")
    public List<AuthorResponse> authors(@RequestParam(required = false) String q) {
        return readService.listAuthors(q);
    }

    /** {@code withCounts=true} adds each category's {@code bookCount} (the search filter panel). */
    @GetMapping("/categories")
    public List<CategoryResponse> categories(@RequestParam(defaultValue = "false") boolean withCounts) {
        return readService.listCategories(withCounts);
    }

    @GetMapping("/publishers")
    public List<PublisherResponse> publishers() {
        return readService.listPublishers();
    }
}
