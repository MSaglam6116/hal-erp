package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The local hal rüsumu (wholesale market fee) calculation snapshot for one {@link HksKunyeAllocation}
 * - at most one row for the entire lifetime of an allocation, enforced by
 * {@code uk_hks_rusum_assessment_allocation}. Created once, at the same time the allocation's
 * SALE_KUNYE_ALLOCATION {@link HksNotification} bildirim is created (see
 * {@code HksNotificationService#create}), since 5957 sayılı Kanun m.44/7 attaches the fee to
 * completion of the bildirim, not to sale completion or allocation confirmation alone.
 *
 * <p><strong>This is a local estimate only - never an official HKS notification outcome, an official
 * assessment, a municipal debt confirmation, or a successful payment</strong>, regardless of its
 * outcome or amount. {@code labDiscountEvaluated} distinguishes "we verified this shipment is
 * ineligible for the halved rate" ({@code true} - the bildirim never declared laboratory analysis,
 * so the full rate is confirmed correct, per Yönetmelik m.44/8) from "we could not check" (which
 * never reaches CALCULATED at all: a bildirim that DID declare analysis has genuinely unresolved
 * eligibility - HAL ERP cannot confirm results were submitted within the statutory 5 business days -
 * so it fails closed to NEEDS_REVIEW instead of presenting a possibly-wrong full-rate amount as
 * final; see {@code HksRusumCalculationService#calculate}). Once the
 * underlying notification reaches CONFIRMED, whatever rüsum figure (if any) it returned is recorded
 * separately in {@code officialRusumAmount} - alongside, never overwriting or correcting, the local
 * calculation - and is itself only opaque remote response evidence, never proof of payment or of a
 * legally confirmed liability (HAL ERP has no visibility into whether or when the buyer actually
 * paid it). No financial posting (receivable, payable, cash or treasury) is ever triggered from this
 * record; it exists purely as an inspectable, traceable local assessment.</p>
 *
 * <p>{@code outcome} and {@code status} are orthogonal: {@code outcome} is the calculation result,
 * {@code status} is this record's own lifecycle. ACTIVE is normal. REVERSED means the allocation's
 * sale was cancelled and it was safe to conclude so locally (HKS never received, or conclusively
 * rejected, the notification). REVERSAL_NEEDS_REVIEW means the sale was cancelled while the
 * notification's fate with HKS was CONFIRMED, still in flight, or otherwise uncertain - an official
 * obligation may already exist, so this never silently auto-reverses (see
 * {@code HksRusumCalculationService#reverseForAllocation}). In every case the original calculation
 * fields are preserved unchanged - the historical fact that it was once calculated is never
 * erased.</p>
 *
 * <p><strong>Recomputation</strong>: the calculation fields are otherwise database-immutable (see
 * {@code protect_hks_rusum_assessment_calculation}) with exactly one narrow exception: a row whose
 * outcome is still NEEDS_REVIEW may be recalculated in place, once, via {@link #recalculateFromReview}
 * (see {@code HksRusumCalculationService#recompute}) - never a second time, since by then the
 * outcome is no longer NEEDS_REVIEW. This keeps the row identity and its audit trail (see
 * {@code HksRusumAssessmentService#recompute}, which records the prior review reason in the audit
 * event) stable, rather than requiring a fragile multi-row supersession chain with its own
 * cross-row uniqueness/atomicity hazards.</p>
 *
 * <p><strong>Note on double-taxation prevention</strong>: at most one assessment exists per
 * <em>allocation</em>, ever. This prevents duplicate rüsum for the same allocation's own event, but
 * it relies on Phase 5C's {@code HksKunyeAllocationLotBinding} ledger to guarantee that two
 * different allocations never represent the same physical goods - it is not, by itself, an
 * independent guarantee against double taxation across allocations. Two allocations against
 * genuinely different portions of the same {@code SaleItem} each get their own correct,
 * proportional assessment; that is correct taxation of two distinct quantities, not a duplicate.</p>
 */
@Entity
@Table(name = "hks_rusum_assessments")
public class HksRusumAssessment {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "kunye_allocation_id", nullable = false, updatable = false)
    private HksKunyeAllocation kunyeAllocation;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "input_notification_id", updatable = false)
    private HksNotification inputNotification;
    @Column(name = "input_evidence_hash", length = 64, updatable = false)
    private String inputEvidenceHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private HksRusumOutcome outcome;
    @Enumerated(EnumType.STRING) @Column(name = "exemption_reason", length = 40) private HksRusumTransactionClassification exemptionReason;
    @Column(name = "review_reason", length = 500) private String reviewReason;
    @Enumerated(EnumType.STRING) @Column(name = "sale_location", length = 20) private HksRusumSaleLocation saleLocation;
    @Column(name = "taxable_base_amount", precision = 19, scale = 2) private BigDecimal taxableBaseAmount;
    @Column(name = "rate_percentage", precision = 7, scale = 4) private BigDecimal ratePercentage;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "rate_schedule_id") private HksRusumRateSchedule rateSchedule;
    @Column(name = "calculated_amount", precision = 19, scale = 2) private BigDecimal calculatedAmount;
    @Column(name = "lab_discount_evaluated") private Boolean labDiscountEvaluated;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private HksRusumAssessmentStatus status;
    @Column(name = "reversed_at") private Instant reversedAt;
    @Column(name = "reversal_reason", length = 500) private String reversalReason;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "official_notification_id") private HksNotification officialNotification;
    @Column(name = "official_rusum_amount", precision = 30, scale = 8) private BigDecimal officialRusumAmount;
    @Column(name = "official_amount_recorded_at") private Instant officialAmountRecordedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksRusumAssessment() {}

    private HksRusumAssessment(Organization organization, HksAccount account, HksKunyeAllocation kunyeAllocation,
            HksRusumOutcome outcome) {
        UUID organizationId = organization.getId();
        if (!organizationId.equals(account.getOrganization().getId())
                || !organizationId.equals(kunyeAllocation.getOrganization().getId())
                || !account.getId().equals(kunyeAllocation.getAccount().getId())) {
            throw new IllegalArgumentException("HKS rüsum assessment tenant mismatch");
        }
        this.organization = organization;
        this.account = account;
        this.kunyeAllocation = kunyeAllocation;
        this.outcome = outcome;
        this.status = HksRusumAssessmentStatus.ACTIVE;
    }

    /**
     * @param labDiscountEvaluated must be {@code true} only when the bildirim's own
     *        {@code sendToAnalysis} flag was confirmed unset (Yönetmelik m.44/8) - a genuine, verified
     *        determination that the halved rate does not apply, never a guess. A bildirim that DID
     *        declare analysis must never reach {@code calculated} at all (see
     *        {@code HksRusumCalculationService#calculate}, which routes it to NEEDS_REVIEW instead),
     *        so {@code false} is not a value this phase's calculation path actually produces here -
     *        it remains accepted for forward/test compatibility, but must never be interpreted as
     *        "full rate applies despite unresolved eligibility."
     */
    public static HksRusumAssessment calculated(Organization organization, HksAccount account,
            HksKunyeAllocation kunyeAllocation, HksRusumSaleLocation saleLocation, BigDecimal taxableBaseAmount,
            BigDecimal ratePercentage, HksRusumRateSchedule rateSchedule, BigDecimal calculatedAmount,
            boolean labDiscountEvaluated) {
        HksRusumAssessment assessment = new HksRusumAssessment(organization, account, kunyeAllocation, HksRusumOutcome.CALCULATED);
        assessment.applyCalculated(saleLocation, taxableBaseAmount, ratePercentage, rateSchedule, calculatedAmount, labDiscountEvaluated);
        return assessment;
    }

    public static HksRusumAssessment notApplicable(Organization organization, HksAccount account,
            HksKunyeAllocation kunyeAllocation, HksRusumTransactionClassification exemptionReason) {
        if (exemptionReason == null || exemptionReason == HksRusumTransactionClassification.TAXABLE) {
            throw new IllegalArgumentException("A NOT_APPLICABLE assessment requires a specific exemption reason");
        }
        HksRusumAssessment assessment = new HksRusumAssessment(organization, account, kunyeAllocation, HksRusumOutcome.NOT_APPLICABLE);
        assessment.exemptionReason = exemptionReason;
        return assessment;
    }

    public static HksRusumAssessment needsReview(Organization organization, HksAccount account,
            HksKunyeAllocation kunyeAllocation, String reviewReason) {
        HksRusumAssessment assessment = new HksRusumAssessment(organization, account, kunyeAllocation, HksRusumOutcome.NEEDS_REVIEW);
        assessment.reviewReason = requireReviewReason(reviewReason);
        return assessment;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void bindInputEvidence(HksNotification notification, String evidenceHash) {
        if (inputNotification != null || inputEvidenceHash != null) {
            throw new IllegalStateException("HKS rüsum input evidence is already frozen");
        }
        if (notification == null || evidenceHash == null || evidenceHash.length() != 64) {
            throw new IllegalArgumentException("HKS rüsum input notification and SHA-256 evidence hash are required");
        }
        inputNotification = notification;
        inputEvidenceHash = evidenceHash;
    }

    /**
     * Recalculates this row in place, once, when (and only when) it is still NEEDS_REVIEW - the sole
     * exception to the calculation fields otherwise being database-immutable (see
     * {@code protect_hks_rusum_assessment_calculation}, which permits a change only while
     * {@code OLD.outcome='NEEDS_REVIEW'}). The caller ({@code HksRusumAssessmentService#recompute})
     * is responsible for recording the prior outcome/review reason in the audit trail before calling
     * this, since it is overwritten here rather than preserved as a separate row.
     */
    public void recalculateFromReview(HksRusumOutcome newOutcome, HksRusumTransactionClassification exemptionReason,
            HksRusumSaleLocation saleLocation, BigDecimal taxableBaseAmount, BigDecimal ratePercentage,
            HksRusumRateSchedule rateSchedule, BigDecimal calculatedAmount, Boolean labDiscountEvaluated) {
        if (this.outcome != HksRusumOutcome.NEEDS_REVIEW) {
            throw new IllegalStateException("Only a NEEDS_REVIEW assessment can be recalculated");
        }
        if (this.status != HksRusumAssessmentStatus.ACTIVE) {
            throw new IllegalStateException("Only an ACTIVE assessment can be recalculated");
        }
        if (newOutcome != HksRusumOutcome.CALCULATED && newOutcome != HksRusumOutcome.NOT_APPLICABLE) {
            throw new IllegalArgumentException(
                    "A recalculation must resolve to CALCULATED or NOT_APPLICABLE - a still-NEEDS_REVIEW "
                            + "recomputation must leave the existing row untouched instead");
        }
        this.outcome = newOutcome;
        this.exemptionReason = null;
        this.reviewReason = null;
        this.saleLocation = null;
        this.taxableBaseAmount = null;
        this.ratePercentage = null;
        this.rateSchedule = null;
        this.calculatedAmount = null;
        this.labDiscountEvaluated = null;
        if (newOutcome == HksRusumOutcome.CALCULATED) {
            applyCalculated(saleLocation, taxableBaseAmount, ratePercentage, rateSchedule, calculatedAmount,
                    Boolean.TRUE.equals(labDiscountEvaluated));
        } else {
            if (exemptionReason == null || exemptionReason == HksRusumTransactionClassification.TAXABLE) {
                throw new IllegalArgumentException("A NOT_APPLICABLE assessment requires a specific exemption reason");
            }
            this.exemptionReason = exemptionReason;
        }
    }

    private void applyCalculated(HksRusumSaleLocation saleLocation, BigDecimal taxableBaseAmount, BigDecimal ratePercentage,
            HksRusumRateSchedule rateSchedule, BigDecimal calculatedAmount, boolean labDiscountEvaluated) {
        if (saleLocation == null || taxableBaseAmount == null || taxableBaseAmount.signum() < 0
                || ratePercentage == null || rateSchedule == null || calculatedAmount == null || calculatedAmount.signum() < 0) {
            throw new IllegalArgumentException("A CALCULATED assessment requires a non-negative base, rate, schedule and amount");
        }
        this.saleLocation = saleLocation;
        this.taxableBaseAmount = taxableBaseAmount;
        this.ratePercentage = ratePercentage;
        this.rateSchedule = rateSchedule;
        this.calculatedAmount = calculatedAmount;
        this.labDiscountEvaluated = labDiscountEvaluated;
    }

    private static String requireReviewReason(String reviewReason) {
        if (reviewReason == null || reviewReason.isBlank()) {
            throw new IllegalArgumentException("A NEEDS_REVIEW assessment requires a review reason");
        }
        return reviewReason.trim();
    }

    /**
     * Marks this assessment REVERSED: safe to conclude locally, because HKS never received, or is
     * conclusively known to have rejected, the notification behind it. Idempotent: a no-op if
     * already REVERSED, mirroring {@link HksKunyeAllocation#reverse}. Not usable once this row is
     * already flagged {@link HksRusumAssessmentStatus#REVERSAL_NEEDS_REVIEW} - that state requires a
     * human to resolve it, not a routine re-reversal.
     */
    public void reverse(String reason, Instant now) {
        if (status == HksRusumAssessmentStatus.REVERSED) return;
        if (status == HksRusumAssessmentStatus.REVERSAL_NEEDS_REVIEW) {
            throw new IllegalStateException("This assessment requires manual review before it can be reversed");
        }
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Reversal reason is required");
        status = HksRusumAssessmentStatus.REVERSED;
        reversedAt = now;
        reversalReason = reason.trim();
    }

    /**
     * Marks this assessment REVERSAL_NEEDS_REVIEW: the allocation's sale was cancelled while the
     * notification's fate with HKS was uncertain or already CONFIRMED, so an official obligation may
     * already exist - see the class javadoc. Idempotent: a no-op if already in this state. Once
     * REVERSED, never downgraded back to review by this method.
     */
    public void flagReversalNeedsReview(String reason, Instant now) {
        if (status == HksRusumAssessmentStatus.REVERSAL_NEEDS_REVIEW) return;
        if (status == HksRusumAssessmentStatus.REVERSED) {
            throw new IllegalStateException("This assessment was already concluded REVERSED");
        }
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Review reason is required");
        status = HksRusumAssessmentStatus.REVERSAL_NEEDS_REVIEW;
        reversedAt = now;
        reversalReason = reason.trim();
    }

    /**
     * Records the notification's CONFIRMED-response evidence: an opaque remote figure (which may
     * itself be absent even when HKS confirmed receipt), never a payment confirmation and never a
     * legally confirmed liability - HAL ERP has no visibility into whether or when the buyer actually
     * paid it. Idempotent on {@code officialAmountRecordedAt} alone, deliberately independent of
     * whether {@code amount} is null, so "HKS confirmed but returned no rüsum figure" is recorded
     * too, not silently dropped.
     */
    public void recordOfficialAmount(HksNotification notification, BigDecimal amount, Instant now) {
        if (officialAmountRecordedAt != null) return;
        if (notification == null) throw new IllegalArgumentException("Notification is required");
        this.officialNotification = notification;
        this.officialRusumAmount = amount;
        this.officialAmountRecordedAt = now;
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public HksKunyeAllocation getKunyeAllocation() { return kunyeAllocation; }
    public HksNotification getInputNotification() { return inputNotification; }
    public String getInputEvidenceHash() { return inputEvidenceHash; }
    public HksRusumOutcome getOutcome() { return outcome; }
    public HksRusumTransactionClassification getExemptionReason() { return exemptionReason; }
    public String getReviewReason() { return reviewReason; }
    public HksRusumSaleLocation getSaleLocation() { return saleLocation; }
    public BigDecimal getTaxableBaseAmount() { return taxableBaseAmount; }
    public BigDecimal getRatePercentage() { return ratePercentage; }
    public HksRusumRateSchedule getRateSchedule() { return rateSchedule; }
    public BigDecimal getCalculatedAmount() { return calculatedAmount; }
    public Boolean getLabDiscountEvaluated() { return labDiscountEvaluated; }
    public HksRusumAssessmentStatus getStatus() { return status; }
    public Instant getReversedAt() { return reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public HksNotification getOfficialNotification() { return officialNotification; }
    public BigDecimal getOfficialRusumAmount() { return officialRusumAmount; }
    public Instant getOfficialAmountRecordedAt() { return officialAmountRecordedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
