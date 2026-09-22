package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateInboundShipmentDraftRequest(
        @NotNull UUID branchId,
        UUID producerId,
        UUID workplaceMappingId,
        @NotEmpty @Size(max = 500) List<@NotNull UUID> observationIds
) {}
