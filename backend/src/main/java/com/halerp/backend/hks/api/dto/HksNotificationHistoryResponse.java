package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksNotificationStatus;
import com.halerp.backend.hks.domain.HksNotificationStatusHistory;

import java.time.Instant;
import java.util.UUID;

public record HksNotificationHistoryResponse(UUID id, HksNotificationStatus fromStatus,
        HksNotificationStatus toStatus, String reasonCategory, String reasonHash,
        Integer attemptNumber, UUID actorId, String workerId, Instant occurredAt) {
    public static HksNotificationHistoryResponse from(HksNotificationStatusHistory value) {
        return new HksNotificationHistoryResponse(value.getId(), value.getFromStatus(), value.getToStatus(),
                value.getReasonCategory(), value.getReasonHash(), value.getAttemptNumber(),
                value.getActor() == null ? null : value.getActor().getId(), value.getWorkerId(), value.getOccurredAt());
    }
}
