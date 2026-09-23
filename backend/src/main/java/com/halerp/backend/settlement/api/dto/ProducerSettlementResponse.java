package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.settlement.domain.ProducerConsignmentSettlement;
import com.halerp.backend.settlement.domain.ProducerSettlementStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The net payable here is a local settlement figure only: confirmation posts a producer-financial
 * ledger movement, it never represents or implies that an HKS notification/rüsum has been paid, and
 * it never represents that the producer has actually received the money (see {@code ProducerPayment}
 * for that, which pays down the producer's overall pooled balance, not this settlement specifically).
 */
public record ProducerSettlementResponse(UUID id, UUID organizationId, UUID companyId, UUID branchId, UUID producerId,
        String settlementNumber, LocalDate cutoffDate, ProducerSettlementStatus status,
        BigDecimal commissionRatePercent, BigDecimal commissionFixedAmount, BigDecimal grossProceedsAmount,
        BigDecimal commissionAmount, BigDecimal deductionsTotal, BigDecimal netPayableAmount, String notes,
        String reviewReason, Instant flaggedForReviewAt, UUID createdByUserId, UUID confirmedByUserId,
        Instant confirmedAt, UUID reversedByUserId, Instant reversedAt, String reversalReason,
        Instant createdAt, Instant updatedAt, List<ProducerSettlementLineResponse> lines,
        List<SettlementDeductionResponse> deductions) {
    public static ProducerSettlementResponse from(ProducerConsignmentSettlement settlement,
            List<ProducerSettlementLineResponse> lines, List<SettlementDeductionResponse> deductions) {
        return new ProducerSettlementResponse(settlement.getId(), settlement.getOrganization().getId(),
                settlement.getCompany().getId(), settlement.getBranch().getId(), settlement.getProducer().getId(),
                settlement.getSettlementNumber(), settlement.getCutoffDate(), settlement.getStatus(),
                settlement.getCommissionRatePercent(), settlement.getCommissionFixedAmount(),
                settlement.getGrossProceedsAmount(), settlement.getCommissionAmount(), settlement.getDeductionsTotal(),
                settlement.getNetPayableAmount(), settlement.getNotes(), settlement.getReviewReason(),
                settlement.getFlaggedForReviewAt(), settlement.getCreatedBy().getId(),
                settlement.getConfirmedBy() == null ? null : settlement.getConfirmedBy().getId(), settlement.getConfirmedAt(),
                settlement.getReversedBy() == null ? null : settlement.getReversedBy().getId(), settlement.getReversedAt(),
                settlement.getReversalReason(), settlement.getCreatedAt(), settlement.getUpdatedAt(), lines, deductions);
    }
}
