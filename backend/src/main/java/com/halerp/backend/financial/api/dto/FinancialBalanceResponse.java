package com.halerp.backend.financial.api.dto;

import com.halerp.backend.financial.domain.FinancialPartyType;

import java.math.BigDecimal;
import java.util.UUID;

public record FinancialBalanceResponse(UUID partyId, FinancialPartyType partyType,
                                       BigDecimal balance, String currency) {}
