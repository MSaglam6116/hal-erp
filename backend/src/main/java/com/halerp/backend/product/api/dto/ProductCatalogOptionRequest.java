package com.halerp.backend.product.api.dto;

import com.halerp.backend.shared.validation.*;
import com.halerp.backend.product.domain.ProductCatalogOptionType;
import jakarta.validation.constraints.*;
public record ProductCatalogOptionRequest(@NotNull ProductCatalogOptionType type,@NotBlank @Size(max=100)@SafeText String name){}
