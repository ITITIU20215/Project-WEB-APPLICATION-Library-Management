package com.library.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ApiExceptionTest {

    @Test
    void factoriesSetTheStatus() {
        assertThat(ApiException.badRequest("INVALID_SORT", "m").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ApiException.forbidden("NOT_OWNER", "m").getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ApiException.notFound("BOOK_NOT_FOUND", "m").getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ApiException.conflict("HOLD_EXISTS", "m").getStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void keepsCodeMessageAndAnUnmodifiableCopyOfParams() {
        Map<String, Object> params = new HashMap<>();
        params.put("limit", 5);
        ApiException ex = ApiException.conflict("LOAN_LIMIT_REACHED", "Loan limit reached (5)", params);
        params.put("limit", 6);

        assertThat(ex.getCode()).isEqualTo("LOAN_LIMIT_REACHED");
        assertThat(ex.getMessage()).isEqualTo("Loan limit reached (5)");
        assertThat(ex.getParams()).containsExactly(Map.entry("limit", 5));
        assertThatThrownBy(() -> ex.getParams().put("x", 1)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void paramsAreNullWhenNoneAreGiven() {
        assertThat(ApiException.notFound("BOOK_NOT_FOUND", "Book not found").getParams()).isNull();
        assertThat(ApiException.notFound("BOOK_NOT_FOUND", "Book not found", Map.of()).getParams()).isNull();
    }

    @Test
    void rejectsAMissingStatusOrCode() {
        assertThatThrownBy(() -> new ApiException(null, "X", "m")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiException(HttpStatus.CONFLICT, null, "m"))
                .isInstanceOf(NullPointerException.class);
    }
}
