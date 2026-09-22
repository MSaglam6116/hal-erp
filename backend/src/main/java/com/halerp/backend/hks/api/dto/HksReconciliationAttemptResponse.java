package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksReconciliationAttempt;
import com.halerp.backend.hks.domain.HksReconciliationDecision;

import java.time.Instant;
import java.util.UUID;

public record HksReconciliationAttemptResponse(UUID id, String queryOperation, String criteriaHash,
        Integer resultCount, HksReconciliationDecision decision, String matchedIdentifierHash,
        String safeFailureCategory, Instant attemptedAt) {
    public static HksReconciliationAttemptResponse from(HksReconciliationAttempt value) {
        return new HksReconciliationAttemptResponse(value.getId(), value.getQueryOperation(), value.getCriteriaHash(),
                value.getResultCount(), value.getDecision(), value.getMatchedIdentifierHash(),
                value.getSafeFailureCategory(), value.getAttemptedAt());
    }
}
