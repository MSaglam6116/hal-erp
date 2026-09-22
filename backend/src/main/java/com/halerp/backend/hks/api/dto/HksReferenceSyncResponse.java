package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksReferenceSyncStatus;

import java.time.Instant;
import java.util.List;

public record HksReferenceSyncResponse(String dataset, String criteriaKey, HksReferenceSyncStatus status,
                                       Instant lastAttemptAt, Instant lastSuccessfulSyncAt,
                                       String lastFailureCategory, String lastRemoteErrorCode,
                                       int cachedEntryCount, List<HksReferenceEntryResponse> entries) {
    public HksReferenceSyncResponse { entries = entries == null ? List.of() : List.copyOf(entries); }
}
