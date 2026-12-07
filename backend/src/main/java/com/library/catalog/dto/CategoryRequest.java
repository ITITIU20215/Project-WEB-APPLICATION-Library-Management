package com.library.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /categories} and {@code PUT /categories/{id}}. The name is unique (F03 BR-5). */
public record CategoryRequest(
        @NotBlank(message = NAME) @Size(max = 100, message = NAME) String name,
        @Size(max = 255, message = "size must be at most 255") String description) {

    private static final String NAME = "must not be blank (max 100)";
}
