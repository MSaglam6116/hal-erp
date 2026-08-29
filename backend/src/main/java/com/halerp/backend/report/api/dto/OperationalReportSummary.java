package com.halerp.backend.report.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record OperationalReportSummary(UUID scopeId, LocalDate from, LocalDate to,
        long salesCount, BigDecimal salesSubtotal, BigDecimal salesChargeTotal, BigDecimal salesTotal,
        long receiptCount, BigDecimal purchaseSubtotal, BigDecimal receiptChargeTotal, BigDecimal producerPayableTotal,
        BigDecimal customerReceivables, long customerReceivableCount,
        BigDecimal producerPayables, long producerPayableCount,
        BigDecimal collections, BigDecimal producerPayments, String currency) {}
