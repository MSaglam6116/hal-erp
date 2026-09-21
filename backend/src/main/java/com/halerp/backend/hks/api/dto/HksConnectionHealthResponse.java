package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksAccountHealthStatus;

import java.time.Instant;
import java.util.UUID;

public record HksConnectionHealthResponse(UUID accountId, HksAccountHealthStatus status,
                                          Instant lastCheckedAt, String safeErrorCategory,
                                          String safeRemoteErrorCode, Long latencyMs) {}
