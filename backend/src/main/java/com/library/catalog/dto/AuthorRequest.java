package com.library.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /authors} and {@code PUT /authors/{id}}. Two authors may share a name (F03 BR-5). */
public record AuthorRequest(
        @NotBlank(message = NAME) @Size(max = 150, message = NAME) String name,
        String bio) {

    private static final String NAME = "must not be blank (max 150)";
}
