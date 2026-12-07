package com.library.inventory.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A copy barcode (F04 BR-1): after trimming and upper-casing, 3-50 letters, digits or {@code -}. Null and
 * blank are invalid.
 */
@Documented
@Constraint(validatedBy = BarcodeValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface Barcode {

    String message() default "3-50 characters: letters, digits or -";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
