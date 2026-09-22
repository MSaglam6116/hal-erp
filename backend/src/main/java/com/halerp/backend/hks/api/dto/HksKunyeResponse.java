package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksKunyeStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HksKunyeResponse(UUID id, UUID organizationId, UUID accountId, String externalKunyeNo,
                               HksKunyeStatus status, String remoteUniqueId, boolean uniqueIdConflict,
                               UUID discoveryObservationId, UUID sourceNotificationId,
                               UUID referenceKunyeId, String referenceExternalKunyeNo,
                               String productExternalId, String varietyExternalId, String quantityUnitExternalId,
                               UUID productMappingId, BigDecimal initialQuantity, String reviewReason,
                               String sourceOperation, Instant firstObservedAt, Instant lastObservedAt,
                               Instant createdAt, Instant updatedAt) {}
