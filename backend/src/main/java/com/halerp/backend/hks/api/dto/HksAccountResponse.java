package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.HksAccountHealthStatus;
import com.halerp.backend.hks.domain.HksAccountMode;
import java.time.Instant;
import java.util.UUID;

public record HksAccountResponse(
        UUID id, UUID organizationId, String label, String environmentProfile,
        HksAccountMode accountMode, boolean enabled, HksAccountHealthStatus healthStatus,
        Instant lastHealthCheckAt, String lastHealthErrorCategory, String lastHealthErrorCode,
        Long lastHealthLatencyMs, boolean configured, boolean usernameConfigured,
        boolean passwordConfigured, boolean servicePasswordConfigured,
        int credentialKeyVersion, long credentialVersion, Instant credentialsUpdatedAt,
        Instant createdAt, Instant updatedAt
) {}
