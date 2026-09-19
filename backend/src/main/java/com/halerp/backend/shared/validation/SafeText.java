package com.halerp.backend.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Free text: Unicode and punctuation allowed; control characters and HTML tags rejected. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SafeText.Validator.class)
@Documented
public @interface SafeText {
    String message() default "Bu alan geçersiz karakterler içeriyor.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<SafeText, String> {
        @Override public boolean isValid(String value, ConstraintValidatorContext context) {
            return InputRules.isSafeText(value);
        }
    }
}
