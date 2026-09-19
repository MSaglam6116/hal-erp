package com.halerp.backend.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** VKN (10 digits) or T.C. Kimlik No (11 digits) with checksum validation. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidTaxNumber.Validator.class)
@Documented
public @interface ValidTaxNumber {
    String message() default "Lütfen geçerli bir vergi numarası girin.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidTaxNumber, String> {
        @Override public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.isBlank() || InputRules.isValidTaxNumber(value.trim());
        }
    }
}
