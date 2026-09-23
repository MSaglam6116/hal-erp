package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateHksKunyeAllocationRequest(@NotNull UUID kunyeId, @NotNull UUID saleItemId,
                                              @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal quantity,
                                              @NotNull UnitOfMeasure unit) {}
