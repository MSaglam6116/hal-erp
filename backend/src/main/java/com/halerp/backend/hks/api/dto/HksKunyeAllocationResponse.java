package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksKunyeAllocationStatus;
import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HksKunyeAllocationResponse(UUID id, UUID organizationId, UUID accountId, UUID kunyeId, UUID saleItemId,
                                         BigDecimal allocatedQuantity, UnitOfMeasure allocatedUnit,
                                         HksKunyeAllocationStatus status, String reviewReason, Instant confirmedAt,
                                         Instant releasedAt, UUID releasedByUserId, String releaseReason,
                                         UUID createdByUserId, Instant createdAt, Instant updatedAt) {}
