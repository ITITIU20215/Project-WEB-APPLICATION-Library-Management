package com.library.catalog.dto;

/** An author, category or publisher inside a {@link BookDetail}: {@code { id, name }}. */
public record NamedRef(Long id, String name) {
}
