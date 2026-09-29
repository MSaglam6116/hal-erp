package com.halerp.backend.financial.api.dto;

import com.halerp.backend.financial.domain.FinancialMovementType;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

public record FinancialMovementResponse(
        UUID id, FinancialMovementType movementType, BigDecimal amount, LocalDate movementDate,
        String referenceType, UUID referenceId, String businessReference, String description,
        UUID reversalOfMovementId, boolean cancellable, Instant createdAt
) {}
