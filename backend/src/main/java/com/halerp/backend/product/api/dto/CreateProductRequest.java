package com.halerp.backend.product.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateProductRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 100) String category,
        @Size(max = 100) String variety,
        @Size(max = 100) String grade,
        @NotNull UnitOfMeasure defaultUnit
) { public CreateProductRequest(String code,String name,String category,UnitOfMeasure defaultUnit){this(code,name,category,null,null,defaultUnit);} }
