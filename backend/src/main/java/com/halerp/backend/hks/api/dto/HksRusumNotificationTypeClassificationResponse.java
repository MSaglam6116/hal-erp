package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksRusumNotificationTypeClassification;
import com.halerp.backend.hks.domain.HksRusumTransactionClassification;

import java.time.Instant;
import java.util.UUID;

public record HksRusumNotificationTypeClassificationResponse(UUID id, UUID organizationId, UUID accountId,
        String referenceExternalId, HksRusumTransactionClassification classification, String notes,
        UUID createdByUserId, Instant createdAt, Instant updatedAt) {
    public static HksRusumNotificationTypeClassificationResponse from(HksRusumNotificationTypeClassification value) {
        return new HksRusumNotificationTypeClassificationResponse(value.getId(), value.getOrganization().getId(),
                value.getAccount().getId(), value.getReferenceExternalId(), value.getClassification(), value.getNotes(),
                value.getCreatedBy().getId(), value.getCreatedAt(), value.getUpdatedAt());
    }
}
