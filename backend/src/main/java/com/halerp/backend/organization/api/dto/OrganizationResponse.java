package com.halerp.backend.organization.api.dto;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String code,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
