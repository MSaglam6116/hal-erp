package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.UUID;

public record BranchInventoryResponse(UUID productId, String productCode, String productName,
                                      UnitOfMeasure unit, BigDecimal totalQuantity) {}
