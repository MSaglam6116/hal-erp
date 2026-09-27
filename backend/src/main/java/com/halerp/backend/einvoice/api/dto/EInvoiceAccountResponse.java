package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.einvoice.domain.EInvoiceAccountHealthStatus;

import java.time.Instant;
import java.util.UUID;

public record EInvoiceAccountResponse(
        UUID id, UUID organizationId, String label, String environmentProfile,
        String senderVkn, String senderAlias, boolean enabled, EInvoiceAccountHealthStatus healthStatus,
        Instant lastHealthCheckAt, String lastHealthErrorCategory, String lastHealthErrorCode,
        Long lastHealthLatencyMs, int credentialKeyVersion, long credentialVersion,
        Instant credentialsUpdatedAt, Instant createdAt, Instant updatedAt
) {}
