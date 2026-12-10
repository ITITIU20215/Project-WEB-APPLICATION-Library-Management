package com.library.catalog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.library.catalog.entity.Category;

/**
 * A category as {@code /categories} returns it (F03).
 *
 * @param bookCount books in the category; only sent for {@code GET /categories?withCounts=true}
 */
public record CategoryResponse(Long id, String name, String description,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long bookCount) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription(), null);
    }

    public CategoryResponse withBookCount(long count) {
        return new CategoryResponse(id, name, description, count);
    }
}
