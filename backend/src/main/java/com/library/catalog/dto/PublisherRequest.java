package com.library.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /publishers} and {@code PUT /publishers/{id}}. The name is unique (F03 BR-5). */
public record PublisherRequest(@NotBlank(message = NAME) @Size(max = 150, message = NAME) String name) {

    private static final String NAME = "must not be blank (max 150)";
}
