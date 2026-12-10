package com.library.config;

import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Endpoints anyone may call without a token (docs/07-api-conventions.md, Authentication). Everything else
 * needs {@code Authorization: Bearer <token>} once F01 switches {@link SecurityConfig} to
 * {@code anyRequest().authenticated()}. A feature that adds a public endpoint adds it here (only Huy edits
 * config/).
 */
public final class PublicEndpoints {

    private static final PathPatternRequestMatcher.Builder PATHS = PathPatternRequestMatcher.withDefaults();

    private static final List<RequestMatcher> MATCHERS = List.of(
            PATHS.matcher(HttpMethod.GET, "/api/v1/health"),
            PATHS.matcher(HttpMethod.POST, "/api/v1/auth/register"),
            PATHS.matcher(HttpMethod.POST, "/api/v1/auth/login"),
            // Swagger UI and the OpenAPI document.
            PATHS.matcher(HttpMethod.GET, "/swagger-ui.html"),
            PATHS.matcher(HttpMethod.GET, "/swagger-ui/**"),
            PATHS.matcher(HttpMethod.GET, "/v3/api-docs/**"),
            // Catalog reads (F03, F05) and a book's reviews (F12). Not /books/{id}/copies: copies are for
            // staff, so a guest gets 401 there.
            PATHS.matcher(HttpMethod.GET, "/api/v1/books"),
            PATHS.matcher(HttpMethod.GET, "/api/v1/books/{id}"),
            PATHS.matcher(HttpMethod.GET, "/api/v1/books/{id}/reviews"),
            PATHS.matcher(HttpMethod.GET, "/api/v1/authors/**"),
            PATHS.matcher(HttpMethod.GET, "/api/v1/categories/**"),
            PATHS.matcher(HttpMethod.GET, "/api/v1/publishers/**"),
            // Loan rules shown on the public rules page (F09).
            PATHS.matcher(HttpMethod.GET, "/api/v1/settings/**"));

    private PublicEndpoints() {
    }

    /** Matches a request to any public endpoint. */
    public static RequestMatcher matcher() {
        return new OrRequestMatcher(MATCHERS);
    }
}
