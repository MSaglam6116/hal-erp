package com.halerp.backend.product.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.time.Instant;
import java.util.UUID;

public record ProductResponse(UUID id, UUID organizationId, String code, String name, String category,
                              UnitOfMeasure defaultUnit, boolean active, Instant createdAt, Instant updatedAt) {}
