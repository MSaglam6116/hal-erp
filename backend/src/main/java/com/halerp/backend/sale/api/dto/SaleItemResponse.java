package com.halerp.backend.sale.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SaleItemResponse(UUID id, UUID productId, BigDecimal quantity, UnitOfMeasure unit,
                               BigDecimal unitPrice, BigDecimal lineTotal, String notes,
                               List<SaleAllocationResponse> allocations) {}
