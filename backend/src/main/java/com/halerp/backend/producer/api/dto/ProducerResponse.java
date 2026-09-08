package com.halerp.backend.producer.api.dto;

import com.halerp.backend.producer.domain.ProducerType;

import java.time.Instant;
import java.util.UUID;

public record ProducerResponse(
        UUID id, String businessNumber, UUID organizationId, ProducerType producerType, String name,
        String nationalId, String taxNumber, String taxOffice, String phone, String email,
        String city, String district, String address, boolean active,
        Instant createdAt, Instant updatedAt
) {}
