package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CorrectHksLotAssociationRequest(@NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal quantity,
                                              @NotNull UnitOfMeasure unit, @NotBlank String reason) {}
