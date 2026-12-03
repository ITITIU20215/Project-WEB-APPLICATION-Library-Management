package com.library.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * The single error body returned by every API endpoint. {@code code} and {@code params} are present
 * only for errors that have them ({@link ApiException}, validation); the frontend translates by
 * {@code code} and falls back to {@code message}.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        @JsonInclude(JsonInclude.Include.NON_NULL) String code,
        String message,
        String path,
        List<FieldErrorItem> fieldErrors,
        @JsonInclude(JsonInclude.Include.NON_NULL) Map<String, Object> params) {

    /** Code sent with {@code 400 Validation failed}; the same one the frontend mock sends. */
    public static final String VALIDATION_CODE = "validation";

    public static ErrorResponse of(HttpStatusCode status, String message, String path) {
        return of(status, null, message, path, List.of(), null);
    }

    public static ErrorResponse of(HttpStatusCode status, String message, String path,
            List<FieldErrorItem> fieldErrors) {
        return of(status, null, message, path, fieldErrors, null);
    }

    public static ErrorResponse of(HttpStatusCode status, String code, String message, String path,
            List<FieldErrorItem> fieldErrors, Map<String, Object> params) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String error = resolved != null ? resolved.getReasonPhrase() : String.valueOf(status.value());
        return new ErrorResponse(Instant.now(), status.value(), error, code, message, path, fieldErrors, params);
    }
}
