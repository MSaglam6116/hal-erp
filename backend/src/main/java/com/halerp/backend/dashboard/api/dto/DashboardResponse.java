package com.halerp.backend.dashboard.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record DashboardResponse(
        BranchSummary branch,
        OperationsSummary operations,
        InventorySummary inventory,
        FinancialSummary financials,
        TodaySummary today
) {
    public record BranchSummary(UUID id, String code, String name) {}
    public record OperationsSummary(Long draftGoodsReceiptCount, Long draftSaleCount) {}
    public record InventorySummary(long rowCount, long positiveRowCount, long zeroRowCount) {}
    public record FinancialSummary(
            BigDecimal customerPositiveBalanceTotal,
            Long customerPositiveBalanceCount,
            BigDecimal producerPositiveBalanceTotal,
            Long producerPositiveBalanceCount
    ) {}
    public record TodaySummary(Long completedSaleCount, BigDecimal completedSaleTotal,
            Long completedReceiptCount, BigDecimal completedReceiptTotal,
            BigDecimal customerCollections, BigDecimal producerPayments) {}
}
