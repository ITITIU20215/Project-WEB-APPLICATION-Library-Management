package com.library.common;

import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;

/**
 * A business error with a stable {@code code} the frontend translates (for example
 * {@code LOAN_LIMIT_REACHED}) and optional {@code params} for the translated text ({@code {limit: 5}}).
 * {@link GlobalExceptionHandler} turns it into an {@link ErrorResponse} with the same status, code,
 * message and params. Codes and their statuses are listed in {@code docs/07-api-conventions.md}; the
 * frontend mock ({@code frontend/src/mocks}) uses the same ones.
 *
 * <p>Example: {@code throw ApiException.conflict("LOAN_LIMIT_REACHED", "Loan limit reached (5)",
 * Map.of("limit", 5));}
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, Object> params;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    public ApiException(HttpStatus status, String code, String message, Map<String, ?> params) {
        super(message);
        this.status = Objects.requireNonNull(status, "status");
        this.code = Objects.requireNonNull(code, "code");
        this.params = params == null || params.isEmpty() ? null : Map.copyOf(params);
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static ApiException badRequest(String code, String message, Map<String, ?> params) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message, params);
    }

    public static ApiException forbidden(String code, String message) {
        return new ApiException(HttpStatus.FORBIDDEN, code, message);
    }

    public static ApiException forbidden(String code, String message, Map<String, ?> params) {
        return new ApiException(HttpStatus.FORBIDDEN, code, message, params);
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static ApiException notFound(String code, String message, Map<String, ?> params) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message, params);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException conflict(String code, String message, Map<String, ?> params) {
        return new ApiException(HttpStatus.CONFLICT, code, message, params);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    /** Unmodifiable, or {@code null} when there are none. */
    public Map<String, Object> getParams() {
        return params;
    }
}
