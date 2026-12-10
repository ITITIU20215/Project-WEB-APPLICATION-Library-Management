package com.library.auth.dto;

/** Shared profile field rules for the auth requests and the staff accounts of F02. */
public final class ProfileRules {

    public static final String PHONE_REGEX = "^[0-9+ ]{8,20}$";
    public static final String PHONE_MESSAGE = "must match ^[0-9+ ]{8,20}$";

    private ProfileRules() {
    }

    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
