package com.library.catalog.dto;

import com.library.catalog.entity.Publisher;

/** A publisher as {@code /publishers} returns it (F03). */
public record PublisherResponse(Long id, String name) {

    public static PublisherResponse from(Publisher publisher) {
        return new PublisherResponse(publisher.getId(), publisher.getName());
    }
}
