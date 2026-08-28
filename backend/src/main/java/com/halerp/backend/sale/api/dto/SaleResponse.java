package com.halerp.backend.sale.api.dto;

import com.halerp.backend.commercial.api.dto.SaleChargeResponse;
import com.halerp.backend.commercial.api.dto.SelectedManualCommercialRuleResponse;
import com.halerp.backend.sale.domain.SaleStatus;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record SaleResponse(
        UUID id, UUID organizationId, UUID companyId, UUID branchId, UUID customerId,
        String saleNumber, LocalDate saleDate, SaleStatus status, String notes,
        BigDecimal subtotal, BigDecimal chargeTotal, BigDecimal totalAmount,
        Instant createdAt, Instant updatedAt, List<SaleItemResponse> items,
        List<SaleChargeResponse> charges,
        List<SelectedManualCommercialRuleResponse> selectedManualCommercialRules
) {}
