package com.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

class PublicEndpointsTest {

    @ParameterizedTest(name = "{0} {1} is public")
    @CsvSource({
            "GET, /api/v1/health",
            "POST, /api/v1/auth/register",
            "POST, /api/v1/auth/login",
            "GET, /swagger-ui.html",
            "GET, /swagger-ui/index.html",
            "GET, /v3/api-docs",
            "GET, /v3/api-docs/swagger-config",
            "GET, /api/v1/books",
            "GET, /api/v1/books/search",
            "GET, /api/v1/books/5",
            "GET, /api/v1/books/5/reviews",
            "GET, /api/v1/authors",
            "GET, /api/v1/authors/3",
            "GET, /api/v1/categories",
            "GET, /api/v1/publishers/2",
            "GET, /api/v1/settings",
            "GET, /api/v1/settings/loan.period.days",
    })
    void isPublic(String method, String path) {
        assertThat(PublicEndpoints.matcher().matches(request(method, path))).isTrue();
    }

    @ParameterizedTest(name = "{0} {1} needs a token")
    @CsvSource({
            "POST, /api/v1/books",
            "PUT, /api/v1/books/5",
            "DELETE, /api/v1/books/5",
            "POST, /api/v1/books/5/reviews",
            "POST, /api/v1/books/5/copies",
            "GET, /api/v1/books/5/copies",
            "PUT, /api/v1/settings/loan.period.days",
            "GET, /api/v1/auth/me",
            "PUT, /api/v1/auth/me/password",
            "GET, /api/v1/me/loans",
            "GET, /api/v1/loans",
            "GET, /api/v1/audit-logs",
            "GET, /api/v1/copies/IU-000001",
            "GET, /api/v1/bookshelf",
            "GET, /api/v1/healthcheck",
    })
    void needsAToken(String method, String path) {
        assertThat(PublicEndpoints.matcher().matches(request(method, path))).isFalse();
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return request;
    }
}
