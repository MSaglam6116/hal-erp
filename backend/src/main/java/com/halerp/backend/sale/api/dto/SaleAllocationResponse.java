package com.halerp.backend.sale.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SaleAllocationResponse(UUID id, UUID lotId, String lotNumber, BigDecimal quantity) {}
