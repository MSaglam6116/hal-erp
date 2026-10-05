package com.halerp.backend.product.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @NotBlank @Size(max = 150) @SafeText String name,
        @Size(max = 100) @SafeText String category,
        @Size(max = 100) @SafeText String variety,
        @Size(max = 100) String grade,
        @NotNull UnitOfMeasure defaultUnit,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal defaultVatRate
) {
    public UpdateProductRequest(@SafeText String name,@SafeText String category,UnitOfMeasure defaultUnit){
        this(name,category,null,null,defaultUnit,null);
    }
}
