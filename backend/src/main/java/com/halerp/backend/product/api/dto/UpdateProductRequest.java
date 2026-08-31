package com.halerp.backend.product.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 100) String category,
        @Size(max = 100) String variety,
        @Size(max = 100) String grade,
        @NotNull UnitOfMeasure defaultUnit
) { public UpdateProductRequest(String name,String category,UnitOfMeasure defaultUnit){this(name,category,null,null,defaultUnit);} }
