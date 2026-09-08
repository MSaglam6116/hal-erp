package com.halerp.backend.customer.api.dto;

import com.halerp.backend.customer.domain.CustomerType;

import java.time.Instant;
import java.util.UUID;

public record CustomerResponse(
        UUID id, String businessNumber, UUID organizationId, CustomerType customerType, String name,
        String nationalId, String taxNumber, String taxOffice, String phone, String email,
        String city, String district, String address, boolean active, Instant createdAt, Instant updatedAt,
        CustomerRiskResponse risk
) {}
