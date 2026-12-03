package com.library.search.dto;

/**
 * What a catalog search (F05) asks for. Every filter that is set must match (AND).
 *
 * @param q keyword matched against the title, subtitle, author names and ISBN; trimmed and cut to
 *     {@value #MAX_QUERY_LENGTH} characters, blank means "browse"
 * @param available only books with at least one {@code AVAILABLE} copy
 */
public record BookSearchCriteria(String q, Long categoryId, Long authorId, String language, boolean available,
        Integer yearFrom, Integer yearTo) {

    public static final int MAX_QUERY_LENGTH = 100;

    public BookSearchCriteria {
        q = cut(blankToNull(q));
        language = blankToNull(language);
    }

    /** Only the keyword, as for a plain search box. */
    public static BookSearchCriteria keyword(String q) {
        return new BookSearchCriteria(q, null, null, null, false, null, null);
    }

    public boolean hasKeyword() {
        return q != null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String cut(String value) {
        if (value == null || value.codePointCount(0, value.length()) <= MAX_QUERY_LENGTH) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, MAX_QUERY_LENGTH)).trim();
    }
}
