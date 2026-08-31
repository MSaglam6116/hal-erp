package com.halerp.backend.product.api.dto;
import com.halerp.backend.product.domain.ProductCatalogOptionType;
import java.time.Instant;import java.util.UUID;
public record ProductCatalogOptionResponse(UUID id,UUID organizationId,ProductCatalogOptionType type,String name,boolean active,Instant createdAt,Instant updatedAt){}
