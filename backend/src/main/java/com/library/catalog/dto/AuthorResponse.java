package com.library.catalog.dto;

import com.library.catalog.entity.Author;

/** An author as {@code /authors} returns it (F03). */
public record AuthorResponse(Long id, String name, String bio) {

    public static AuthorResponse from(Author author) {
        return new AuthorResponse(author.getId(), author.getName(), author.getBio());
    }
}
