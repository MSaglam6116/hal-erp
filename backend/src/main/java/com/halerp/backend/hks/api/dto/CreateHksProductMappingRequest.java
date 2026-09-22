package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateHksProductMappingRequest(@NotBlank String hksProductId, String hksVarietyId,
                                             String hksQuantityUnitId, @NotNull UUID officialProductId,
                                             UUID officialVariantId) {}
