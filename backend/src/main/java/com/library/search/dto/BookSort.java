package com.library.search.dto;

import com.library.common.ApiException;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/** The {@code sort} values a catalog search (F05) accepts, spelled as the client sends them. */
public enum BookSort {
    /** ISBN match, then title starts with the keyword, then title or subtitle contains it, then author. */
    RELEVANCE("relevance"),
    TITLE("title,asc"),
    /** Newest first; books without a year last. */
    PUBLICATION_YEAR("publicationYear,desc"),
    /** Most loans first. */
    POPULARITY("popularity,desc"),
    /** Most recently added first. */
    CREATED_AT("createdAt,desc");

    private static final String ALLOWED =
            Arrays.stream(values()).map(BookSort::value).collect(Collectors.joining(", "));

    private final String value;

    BookSort(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    /**
     * The sort for {@code value}; without one, {@link #RELEVANCE} when there is a keyword and
     * {@link #CREATED_AT} otherwise.
     *
     * @throws ApiException {@code 400 INVALID_SORT} with the allowed values for an unknown value
     */
    public static BookSort parse(String value, boolean hasKeyword) {
        if (value == null || value.isBlank()) {
            return hasKeyword ? RELEVANCE : CREATED_AT;
        }
        String wanted = value.trim();
        for (BookSort sort : values()) {
            if (sort.value.equals(wanted)) {
                return sort;
            }
        }
        throw ApiException.badRequest("INVALID_SORT", "sort must be one of " + ALLOWED, Map.of("allowed", ALLOWED));
    }
}
