package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Safe metadata only: encrypted/plain payload, nonce and key material are never serialized. */
public record HksNotificationResponse(
        UUID id, UUID organizationId, UUID accountId, UUID branchId,
        HksNotificationSourceType sourceType, UUID sourceId, int commandVersion,
        HksNotificationStatus status, int attemptCount, Instant nextAttemptAt,
        String lastErrorCategory, String lastErrorCode, Instant confirmedAt,
        String returnedUniqueId, String returnedKunyeNo, BigDecimal returnedRusumMiktari,
        String responseHash, Instant createdAt, Instant updatedAt) {
    public static HksNotificationResponse from(HksNotification value) {
        return new HksNotificationResponse(value.getId(), value.getOrganization().getId(), value.getAccount().getId(),
                value.getBranch().getId(), value.getSourceType(), value.getSourceId(), value.getCommandVersion(),
                value.getStatus(), value.getAttemptCount(), value.getNextAttemptAt(), value.getLastErrorCategory(),
                value.getLastErrorCode(), value.getConfirmedAt(), value.getReturnedUniqueId(),
                value.getReturnedKunyeNo(), value.getReturnedRusumMiktari(), value.getResponseHash(),
                value.getCreatedAt(), value.getUpdatedAt());
    }
}
