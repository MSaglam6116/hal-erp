package com.halerp.backend.settlement.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A producer-specific consignment settlement (icmal): the durable aggregate that turns eligible,
 * not-yet-settled consignment sale portions (see {@link ProducerSettlementLine}) into a frozen
 * gross-proceeds/commission/deductions/net-payable snapshot, per 5957 sayılı Kanun's commission-agent
 * model (see {@code docs/domain/TRADER_COMMISSION_AGENT_ANALYSIS.md}).
 *
 * <p>Commission is an explicit, operator-entered, frozen settlement input - either a percentage of
 * {@code grossProceedsAmount} or a fixed amount - never auto-derived from an existing
 * {@code CommercialChargeDefinition} (those are scoped to SALE/GOODS_RECEIPT transactions with
 * different semantics; see {@code CommercialTransactionType}) and never auto-derived from a Phase 5E
 * {@code HksRusumAssessment} (whose legal liability, finality and contractual deductibility are
 * unverified). This keeps the settlement's numbers fully attributable to a human decision, not an
 * unverified inference.</p>
 *
 * <p>Lifecycle: DRAFT is freely recalculable and posts nothing. CONFIRMED freezes the snapshot
 * (enforced at the database level - see V50's {@code protect_producer_settlement_calculation}) and
 * posts exactly one {@code PRODUCER_SETTLEMENT} financial movement. REVERSED compensates a CONFIRMED
 * settlement and releases its lines. NEEDS_REVIEW means a CONFIRMED settlement's underlying evidence
 * changed after confirmation (a settled sale was later cancelled) - never silently reversed or
 * edited; see {@code ProducerSettlementService#flagForCancelledAllocations}.</p>
 */
@Entity
@Table(name = "producer_consignment_settlements")
public class ProducerConsignmentSettlement {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false, updatable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false, updatable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "producer_id", nullable = false, updatable = false)
    private Producer producer;
    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT, writable = true)
    @Column(name = "settlement_number", nullable = false, length = 100, updatable = false)
    private String settlementNumber;
    @Column(name = "cutoff_date", nullable = false) private LocalDate cutoffDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ProducerSettlementStatus status;
    @Column(name = "commission_rate_percent", precision = 7, scale = 4) private BigDecimal commissionRatePercent;
    @Column(name = "commission_fixed_amount", precision = 19, scale = 2) private BigDecimal commissionFixedAmount;
    @Column(name = "gross_proceeds_amount", nullable = false, precision = 19, scale = 2) private BigDecimal grossProceedsAmount;
    @Column(name = "commission_amount", nullable = false, precision = 19, scale = 2) private BigDecimal commissionAmount;
    @Column(name = "deductions_total", nullable = false, precision = 19, scale = 2) private BigDecimal deductionsTotal;
    @Column(name = "net_payable_amount", nullable = false, precision = 19, scale = 2) private BigDecimal netPayableAmount;
    @Column(length = 1000) private String notes;
    @Column(name = "review_reason", length = 500) private String reviewReason;
    @Column(name = "flagged_for_review_at") private Instant flaggedForReviewAt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
    private AppUser createdBy;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "confirmed_by_user_id") private AppUser confirmedBy;
    @Column(name = "confirmed_at") private Instant confirmedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "reversed_by_user_id") private AppUser reversedBy;
    @Column(name = "reversed_at") private Instant reversedAt;
    @Column(name = "reversal_reason", length = 500) private String reversalReason;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected ProducerConsignmentSettlement() {}

    public ProducerConsignmentSettlement(Organization organization, Company company, Branch branch, Producer producer,
            LocalDate cutoffDate, BigDecimal commissionRatePercent, BigDecimal commissionFixedAmount, String notes,
            AppUser createdBy) {
        UUID organizationId = organization.getId();
        if (!organizationId.equals(company.getOrganization().getId())
                || !organizationId.equals(branch.getCompany().getOrganization().getId())
                || !organizationId.equals(producer.getOrganization().getId())) {
            throw new IllegalArgumentException("Producer consignment settlement tenant mismatch");
        }
        if (cutoffDate == null) throw new IllegalArgumentException("Cutoff date is required");
        if (commissionRatePercent != null && commissionFixedAmount != null) {
            throw new IllegalArgumentException("Provide either a commission rate or a fixed amount, not both");
        }
        if (commissionRatePercent != null && (commissionRatePercent.signum() < 0 || commissionRatePercent.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new IllegalArgumentException("Commission rate must be between 0 and 100");
        }
        if (commissionFixedAmount != null && commissionFixedAmount.signum() < 0) {
            throw new IllegalArgumentException("Commission fixed amount cannot be negative");
        }
        this.organization = organization;
        this.company = company;
        this.branch = branch;
        this.producer = producer;
        this.cutoffDate = cutoffDate;
        this.commissionRatePercent = commissionRatePercent;
        this.commissionFixedAmount = commissionFixedAmount;
        this.notes = notes == null || notes.isBlank() ? null : notes.trim();
        this.createdBy = createdBy;
        this.status = ProducerSettlementStatus.DRAFT;
        this.grossProceedsAmount = BigDecimal.ZERO.setScale(2);
        this.commissionAmount = BigDecimal.ZERO.setScale(2);
        this.deductionsTotal = BigDecimal.ZERO.setScale(2);
        this.netPayableAmount = BigDecimal.ZERO.setScale(2);
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void updateDraftInputs(LocalDate cutoffDate, BigDecimal commissionRatePercent, BigDecimal commissionFixedAmount, String notes) {
        requireDraft();
        validateInputs(cutoffDate, commissionRatePercent, commissionFixedAmount);
        this.cutoffDate = cutoffDate;
        this.commissionRatePercent = commissionRatePercent;
        this.commissionFixedAmount = commissionFixedAmount;
        this.notes = notes == null || notes.isBlank() ? null : notes.trim();
    }

    private static void validateInputs(LocalDate cutoffDate, BigDecimal commissionRatePercent,
            BigDecimal commissionFixedAmount) {
        if (cutoffDate == null) throw new IllegalArgumentException("Cutoff date is required");
        if (commissionRatePercent != null && commissionFixedAmount != null) {
            throw new IllegalArgumentException("Provide either a commission rate or a fixed amount, not both");
        }
        if (commissionRatePercent != null && (commissionRatePercent.signum() < 0
                || commissionRatePercent.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new IllegalArgumentException("Commission rate must be between 0 and 100");
        }
        if (commissionFixedAmount != null && commissionFixedAmount.signum() < 0) {
            throw new IllegalArgumentException("Commission fixed amount cannot be negative");
        }
    }

    /** Only ever called on a DRAFT, replacing the computed totals with a fresh calculation. */
    public void applyCalculation(BigDecimal grossProceedsAmount, BigDecimal commissionAmount, BigDecimal deductionsTotal) {
        requireDraft();
        if (grossProceedsAmount.signum() < 0 || commissionAmount.signum() < 0 || deductionsTotal.signum() < 0) {
            throw new IllegalArgumentException("Settlement amounts cannot be negative");
        }
        this.grossProceedsAmount = grossProceedsAmount;
        this.commissionAmount = commissionAmount;
        this.deductionsTotal = deductionsTotal;
        this.netPayableAmount = grossProceedsAmount.subtract(commissionAmount).subtract(deductionsTotal);
    }

    public void confirm(AppUser actor, Instant now) {
        requireDraft();
        if (grossProceedsAmount.signum() <= 0) {
            throw new IllegalStateException("A settlement with no attributable gross proceeds cannot be confirmed");
        }
        if (netPayableAmount.signum() <= 0) {
            throw new IllegalStateException("A settlement with a zero or negative net payable cannot be confirmed - "
                    + "reduce commission/deductions or add more eligible sale portions first");
        }
        this.status = ProducerSettlementStatus.CONFIRMED;
        this.confirmedBy = actor;
        this.confirmedAt = now;
    }

    /** Idempotent: a no-op if already REVERSED. Usable from CONFIRMED or NEEDS_REVIEW. */
    public void reverse(AppUser actor, Instant now, String reason) {
        if (status == ProducerSettlementStatus.REVERSED) return;
        if (status != ProducerSettlementStatus.CONFIRMED && status != ProducerSettlementStatus.NEEDS_REVIEW) {
            throw new IllegalStateException("Only a CONFIRMED or NEEDS_REVIEW settlement can be reversed");
        }
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Reversal reason is required");
        this.status = ProducerSettlementStatus.REVERSED;
        this.reversedBy = actor;
        this.reversedAt = now;
        this.reversalReason = reason.trim();
    }

    /**
     * Idempotent: a no-op if already NEEDS_REVIEW. See
     * {@code ProducerSettlementService#flagForCancelledAllocations} - a sale portion already paid
     * through this settlement was cancelled afterward; the settlement is never silently corrected.
     */
    public void flagNeedsReview(String reason, Instant now) {
        if (status == ProducerSettlementStatus.NEEDS_REVIEW) return;
        if (status != ProducerSettlementStatus.CONFIRMED) {
            throw new IllegalStateException("Only a CONFIRMED settlement can be flagged for review");
        }
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Review reason is required");
        this.status = ProducerSettlementStatus.NEEDS_REVIEW;
        this.reviewReason = reason.trim();
        this.flaggedForReviewAt = now;
    }

    private void requireDraft() {
        if (status != ProducerSettlementStatus.DRAFT) throw new IllegalStateException("Settlement must be DRAFT");
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Producer getProducer() { return producer; }
    public String getSettlementNumber() { return settlementNumber; }
    public LocalDate getCutoffDate() { return cutoffDate; }
    public ProducerSettlementStatus getStatus() { return status; }
    public BigDecimal getCommissionRatePercent() { return commissionRatePercent; }
    public BigDecimal getCommissionFixedAmount() { return commissionFixedAmount; }
    public BigDecimal getGrossProceedsAmount() { return grossProceedsAmount; }
    public BigDecimal getCommissionAmount() { return commissionAmount; }
    public BigDecimal getDeductionsTotal() { return deductionsTotal; }
    public BigDecimal getNetPayableAmount() { return netPayableAmount; }
    public String getNotes() { return notes; }
    public String getReviewReason() { return reviewReason; }
    public Instant getFlaggedForReviewAt() { return flaggedForReviewAt; }
    public AppUser getCreatedBy() { return createdBy; }
    public AppUser getConfirmedBy() { return confirmedBy; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public AppUser getReversedBy() { return reversedBy; }
    public Instant getReversedAt() { return reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
