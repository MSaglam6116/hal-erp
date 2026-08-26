package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record GoodsReceiptChargeResponse(
        UUID id, UUID chargeDefinitionId, String chargeCode, String chargeName,
        CommercialChargeType chargeType, CommercialCalculationType calculationType,
        CommercialTransactionType transactionType, CommercialEffect effect, CommercialBaseType baseType,
        BigDecimal ratePercent, BigDecimal fixedAmount, BigDecimal baseAmount,
        BigDecimal amount, BigDecimal signedAmount, Instant createdAt
) {}
