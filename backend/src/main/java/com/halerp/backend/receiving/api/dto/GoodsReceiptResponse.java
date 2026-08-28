package com.halerp.backend.receiving.api.dto;

import com.halerp.backend.commercial.api.dto.GoodsReceiptChargeResponse;
import com.halerp.backend.commercial.api.dto.SelectedManualCommercialRuleResponse;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record GoodsReceiptResponse(
        UUID id, UUID organizationId, UUID companyId, UUID branchId, UUID producerId,
        String receiptNumber, LocalDate receiptDate, GoodsReceiptStatus status, String notes,
        BigDecimal purchaseSubtotal, BigDecimal chargeTotal, BigDecimal producerPayableAmount,
        Instant createdAt, Instant updatedAt, List<GoodsReceiptItemResponse> items,
        List<GoodsReceiptChargeResponse> charges,
        List<SelectedManualCommercialRuleResponse> selectedManualCommercialRules
) {}
