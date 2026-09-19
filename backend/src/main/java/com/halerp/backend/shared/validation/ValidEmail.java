package com.halerp.backend.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Null and blank pass: optionality is expressed with NotBlank. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidEmail.Validator.class)
@Documented
public @interface ValidEmail {
    String message() default "Lütfen geçerli bir e-posta adresi girin.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidEmail, String> {
        @Override public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.isBlank() || InputRules.isValidEmail(value);
        }
    }
}
