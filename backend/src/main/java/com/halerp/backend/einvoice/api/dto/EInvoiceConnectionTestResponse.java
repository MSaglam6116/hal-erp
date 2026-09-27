package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.einvoice.domain.EInvoiceAccountHealthStatus;

import java.time.Instant;
import java.util.UUID;

public record EInvoiceConnectionTestResponse(UUID accountId, EInvoiceAccountHealthStatus status,
                                             Instant lastCheckedAt, String safeErrorCategory,
                                             String safeRemoteErrorCode, Long latencyMs) {}
