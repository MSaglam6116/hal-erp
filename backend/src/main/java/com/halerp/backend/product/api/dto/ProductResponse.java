package com.halerp.backend.product.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(UUID id,UUID organizationId,String code,String name,String displayName,
                              UUID categoryId,String category,UUID varietyId,String variety,UUID gradeId,String grade,
                              UnitOfMeasure defaultUnit,BigDecimal defaultVatRate,boolean active,String imageUrl,Instant imageUpdatedAt,
                              Instant createdAt,Instant updatedAt,String source,UUID officialVariantId,
                              String officialProductName,String officialVariantName,String notificationUnit) {}
