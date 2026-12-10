package com.library.inventory.validation;

import com.library.inventory.service.CopyReadService;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/** Checks {@link Barcode}: the code as it will be stored (trimmed, upper-case) must match. */
public class BarcodeValidator implements ConstraintValidator<Barcode, String> {

    private static final Pattern BARCODE = Pattern.compile("[A-Z0-9-]{3,50}");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return isValid(value);
    }

    public static boolean isValid(String value) {
        return BARCODE.matcher(CopyReadService.normalizeBarcode(value)).matches();
    }
}
