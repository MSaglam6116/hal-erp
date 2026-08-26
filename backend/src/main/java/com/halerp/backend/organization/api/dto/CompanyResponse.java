package com.halerp.backend.organization.api.dto;

import java.time.Instant;
import java.util.UUID;

public record CompanyResponse(
        UUID id,
        UUID organizationId,
        String name,
        String legalName,
        String taxNumber,
        String taxOffice,
        String phone,
        String email,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
