package com.halerp.backend.organization.api.dto;

import java.time.Instant;
import java.util.UUID;

public record BranchResponse(
        UUID id,
        UUID companyId,
        String name,
        String code,
        String city,
        String district,
        String address,
        String phone,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
