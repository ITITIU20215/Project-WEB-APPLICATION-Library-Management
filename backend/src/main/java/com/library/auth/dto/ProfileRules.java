package com.library.auth.dto;

/** Shared profile field rules for the auth requests. */
final class ProfileRules {

    static final String PHONE_REGEX = "^[0-9+ ]{8,20}$";
    static final String PHONE_MESSAGE = "must match ^[0-9+ ]{8,20}$";

    private ProfileRules() {
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
