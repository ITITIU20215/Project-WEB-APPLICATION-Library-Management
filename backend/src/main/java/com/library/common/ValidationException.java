package com.library.common;

import java.util.List;

/**
 * A {@code 400 Validation failed} found by a service rather than by Bean Validation, for example an
 * author id that does not exist. {@link GlobalExceptionHandler} returns it like a {@code @Valid} failure:
 * code {@code validation} and one {@code fieldErrors} entry per problem, so the form shows each message on
 * its field.
 */
public class ValidationException extends RuntimeException {

    private final List<FieldErrorItem> fieldErrors;

    public ValidationException(List<FieldErrorItem> fieldErrors) {
        super("Validation failed");
        if (fieldErrors == null || fieldErrors.isEmpty()) {
            throw new IllegalArgumentException("fieldErrors must not be empty");
        }
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    /** One problem on one field. */
    public static ValidationException of(String field, String message) {
        return new ValidationException(List.of(new FieldErrorItem(field, message)));
    }

    public List<FieldErrorItem> getFieldErrors() {
        return fieldErrors;
    }
}
