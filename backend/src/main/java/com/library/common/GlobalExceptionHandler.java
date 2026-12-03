package com.library.common;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converts every exception into {@link ErrorResponse}. Spring MVC's own exceptions
 * (404, 405, 400, 415, ...) keep their status codes through the base class.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldErrorItem> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorItem(error.getField(), error.getDefaultMessage()))
                .toList();
        ErrorResponse body = ErrorResponse.of(status, ErrorResponse.VALIDATION_CODE, "Validation failed",
                pathOf(request), fieldErrors, null);
        return ResponseEntity.status(status).headers(headers).body(body);
    }

    /** Business errors from services: status, code, message and params as thrown. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex, WebRequest request) {
        ErrorResponse body = ErrorResponse.of(ex.getStatus(), ex.getCode(), ex.getMessage(), pathOf(request),
                List.of(), ex.getParams());
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        ErrorResponse error = ErrorResponse.of(statusCode, ex.getMessage(), pathOf(request));
        return ResponseEntity.status(statusCode).headers(headers).body(error);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatus(ResponseStatusException ex, WebRequest request) {
        ErrorResponse body = ErrorResponse.of(ex.getStatusCode(), ex.getReason(), pathOf(request));
        return ResponseEntity.status(ex.getStatusCode()).body(body);
    }

    /**
     * Safety net for database constraint violations (unique email, ISBN, barcode, one active loan per
     * copy, ...). Services should still catch {@link DataIntegrityViolationException} themselves and
     * throw a {@code 409} with a specific message. This handler only stops a missed one from becoming
     * a {@code 500}. The database message is logged, never returned, because it names tables and
     * columns.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex,
            WebRequest request) {
        log.warn("Data integrity violation on {}: {}", pathOf(request), ex.getMostSpecificCause().getMessage());
        ErrorResponse body = ErrorResponse.of(HttpStatus.CONFLICT,
                "The request conflicts with existing data", pathOf(request));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        ErrorResponse body = ErrorResponse.of(HttpStatus.FORBIDDEN, "Access denied", pathOf(request));
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unexpected error", ex);
        ErrorResponse body = ErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error", pathOf(request));
        return ResponseEntity.internalServerError().body(body);
    }

    private static String pathOf(WebRequest request) {
        if (request instanceof ServletWebRequest servletRequest) {
            return servletRequest.getRequest().getRequestURI();
        }
        return null;
    }
}
