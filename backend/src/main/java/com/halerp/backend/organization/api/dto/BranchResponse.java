package com.halerp.backend.organization.api.dto;

import java.time.Instant;
import java.util.UUID;
import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.OperatingModePolicy;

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
        OperatingModePolicy operatingModePolicy,
        BusinessMode defaultBusinessMode,
        Instant createdAt,
        Instant updatedAt
) {
}
