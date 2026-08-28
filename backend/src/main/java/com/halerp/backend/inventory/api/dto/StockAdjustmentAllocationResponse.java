package com.halerp.backend.inventory.api.dto;
import java.math.BigDecimal;
import java.util.UUID;
public record StockAdjustmentAllocationResponse(UUID id, UUID lotId, String lotNumber, BigDecimal quantity) {}
