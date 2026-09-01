package com.halerp.backend.financial.api.dto;

import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.domain.FinancialPartyType;
import com.halerp.backend.shared.api.PageResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record FinancialStatementResponse(
        UUID partyId,
        FinancialPartyType partyType,
        LocalDate from,
        LocalDate to,
        FinancialMovementType movementType,
        BigDecimal openingBalance,
        BigDecimal periodMovementTotal,
        BigDecimal closingBalance,
        String currency,
        PageResponse<FinancialMovementResponse> movements
) {}
