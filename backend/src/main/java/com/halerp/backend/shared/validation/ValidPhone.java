package com.halerp.backend.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Null and blank pass; accepted forms are normalised to E.164 by the services. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPhone.Validator.class)
@Documented
public @interface ValidPhone {
    String message() default "Lütfen geçerli bir telefon numarası girin.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidPhone, String> {
        @Override public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.isBlank() || InputRules.isValidPhone(value);
        }
    }
}
