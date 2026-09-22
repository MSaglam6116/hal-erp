package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HksSubmissionAttemptResponse(
        UUID id, int attemptNumber, Instant claimedAt, Instant dispatchStartedAt, Instant completedAt,
        HksDeliveryCertainty deliveryCertainty, HksSubmissionOutcome outcome, Integer httpStatus,
        String responseHash, String returnedUniqueId, String returnedKunyeNo, BigDecimal returnedRusumMiktari,
        String retryDecision, String failureCategory, String failureCode) {
    public static HksSubmissionAttemptResponse from(HksSubmissionAttempt value) {
        return new HksSubmissionAttemptResponse(value.getId(), value.getAttemptNumber(), value.getClaimedAt(),
                value.getDispatchStartedAt(), value.getCompletedAt(), value.getDeliveryCertainty(),
                value.getTransportOutcome(), value.getHttpStatus(), value.getResponseHash(),
                value.getReturnedUniqueId(), value.getReturnedKunyeNo(), value.getReturnedRusumMiktari(),
                value.getRetryDecision(), value.getFailureCategory(), value.getFailureCode());
    }
}
