package com.library.common;

/**
 * Builds {@code LIKE} patterns from user text, with {@code !} as the escape character (as the F05 search
 * does; a backslash would need escaping twice on the way to MySQL).
 */
public final class LikePatterns {

    /** Put {@code escape '!'} after the {@code like} in the query. */
    public static final char ESCAPE = '!';

    private LikePatterns() {
    }

    /** {@code %text%} with {@code %}, {@code _} and {@code !} escaped; {@code null} for blank text. */
    public static String contains(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String escaped = text.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
