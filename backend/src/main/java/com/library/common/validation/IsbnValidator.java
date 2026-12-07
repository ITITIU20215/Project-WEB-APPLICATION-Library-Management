package com.library.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Locale;

/** Checks {@link Isbn}. Same rule as the frontend's {@code utils/isbn.js}. */
public class IsbnValidator implements ConstraintValidator<Isbn, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return isValid(value);
    }

    /** The ISBN as stored: without hyphens or spaces, upper case (an ISBN-10 may end in {@code X}). */
    public static String normalize(String raw) {
        return raw == null ? "" : raw.replaceAll("[-\\s]", "").toUpperCase(Locale.ROOT);
    }

    /** An ISBN-10 or ISBN-13 with a correct check digit, after {@link #normalize}. */
    public static boolean isValid(String raw) {
        String s = normalize(raw);
        if (s.matches("\\d{9}[\\dX]")) {
            int sum = 0;
            for (int i = 0; i < 10; i++) {
                int digit = s.charAt(i) == 'X' ? 10 : s.charAt(i) - '0';
                sum += digit * (10 - i);
            }
            return sum % 11 == 0;
        }
        if (s.matches("\\d{13}")) {
            int sum = 0;
            for (int i = 0; i < 13; i++) {
                sum += (s.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            }
            return sum % 10 == 0;
        }
        return false;
    }
}
