package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksLotAssociationStatus;
import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HksLotAssociationResponse(UUID id, UUID organizationId, UUID accountId, UUID kunyeId, UUID lotId,
                                        BigDecimal associatedQuantity, UnitOfMeasure associatedUnit,
                                        HksLotAssociationStatus status, UUID correctsAssociationId,
                                        Instant releasedAt, UUID releasedByUserId, String releaseReason,
                                        UUID createdByUserId, Instant createdAt, Instant updatedAt) {}
