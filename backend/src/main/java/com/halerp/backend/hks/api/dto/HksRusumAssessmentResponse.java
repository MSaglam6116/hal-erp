package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * This is always a local estimate - never an official HKS notification outcome, an official
 * assessment, a municipal debt confirmation, or proof of payment. {@code officialRusumAmount}/
 * {@code officialNotificationId}/{@code officialAmountRecordedAt} are opaque remote response
 * evidence only, recorded once the underlying bildirim reaches CONFIRMED - not a correction of
 * {@code calculatedAmount} and not a payment confirmation. {@code labDiscountEvaluated=true} on a
 * CALCULATED outcome means analysis was confirmed not declared for this bildirim (Yönetmelik
 * m.44/8) - a verified determination, not an absence of evidence: a bildirim that DID declare
 * analysis never reaches CALCULATED at all (see {@link HksRusumOutcome#NEEDS_REVIEW}).
 * {@code rateSourceCitation}/{@code rateVerificationNote} are copied from the (permanently
 * immutable, see {@code protect_hks_rusum_rate_schedule_provenance}) rate schedule used, so this
 * response alone carries the legal citation and its honest confidence caveat without a second
 * lookup. See {@link HksRusumAssessment}.
 */
public record HksRusumAssessmentResponse(UUID id, UUID organizationId, UUID accountId, UUID kunyeAllocationId,
        UUID saleItemId, UUID kunyeId, HksRusumOutcome outcome, HksRusumTransactionClassification exemptionReason,
        String reviewReason, HksRusumSaleLocation saleLocation, BigDecimal taxableBaseAmount, BigDecimal ratePercentage,
        UUID rateScheduleId, String rateSourceCitation, String rateVerificationNote, BigDecimal calculatedAmount,
        Boolean labDiscountEvaluated, HksRusumAssessmentStatus status, Instant reversedAt, String reversalReason,
        UUID officialNotificationId, BigDecimal officialRusumAmount, Instant officialAmountRecordedAt,
        Instant createdAt, Instant updatedAt) {
    public static HksRusumAssessmentResponse from(HksRusumAssessment assessment) {
        HksKunyeAllocation allocation = assessment.getKunyeAllocation();
        HksRusumRateSchedule rateSchedule = assessment.getRateSchedule();
        return new HksRusumAssessmentResponse(assessment.getId(), assessment.getOrganization().getId(),
                assessment.getAccount().getId(), allocation.getId(), allocation.getSaleItem().getId(),
                allocation.getKunye().getId(), assessment.getOutcome(), assessment.getExemptionReason(),
                assessment.getReviewReason(), assessment.getSaleLocation(), assessment.getTaxableBaseAmount(),
                assessment.getRatePercentage(), rateSchedule == null ? null : rateSchedule.getId(),
                rateSchedule == null ? null : rateSchedule.getSourceCitation(),
                rateSchedule == null ? null : rateSchedule.getVerificationNote(),
                assessment.getCalculatedAmount(), assessment.getLabDiscountEvaluated(), assessment.getStatus(),
                assessment.getReversedAt(), assessment.getReversalReason(),
                assessment.getOfficialNotification() == null ? null : assessment.getOfficialNotification().getId(),
                assessment.getOfficialRusumAmount(), assessment.getOfficialAmountRecordedAt(),
                assessment.getCreatedAt(), assessment.getUpdatedAt());
    }
}
