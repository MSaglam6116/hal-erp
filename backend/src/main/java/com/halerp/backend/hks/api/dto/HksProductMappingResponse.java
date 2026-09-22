package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksProductMappingStatus;

import java.time.Instant;
import java.util.UUID;

public record HksProductMappingResponse(UUID id, UUID organizationId, UUID accountId,
                                        String hksProductId, String hksVarietyId, String hksQuantityUnitId,
                                        UUID officialProductId, UUID officialVariantId,
                                        HksProductMappingStatus status, Instant approvedAt,
                                        UUID approvedByUserId, Instant createdAt, Instant updatedAt) {}
