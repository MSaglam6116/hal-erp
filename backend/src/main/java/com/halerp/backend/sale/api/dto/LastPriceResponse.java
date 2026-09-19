package com.halerp.backend.sale.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record LastPriceResponse(UUID productId, String unit, BigDecimal unitPrice, LocalDate saleDate, String saleNumber) {}
