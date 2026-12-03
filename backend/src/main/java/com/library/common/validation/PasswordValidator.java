package com.library.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Checks {@link Password}. Same rule as the frontend mock ({@code PASSWORD_RE}). */
public class PasswordValidator implements ConstraintValidator<Password, String> {

    public static final int MAX_BYTES = 72;

    private static final Pattern RULE = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,72}$", Pattern.DOTALL);

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return RULE.matcher(value).matches() && fitsBcrypt(value);
    }

    /** BCrypt only uses the first 72 bytes and Spring's encoder rejects longer input. */
    public static boolean fitsBcrypt(String raw) {
        return raw.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
