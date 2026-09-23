package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Explicit regulatory quantity allocation of one {@link SaleItem} against one {@link HksKunye}.
 * A distinct aggregate from both: it never posts stock, never creates inventory/financial
 * movements, and never touches {@code SaleItemLotAllocation}. Many-to-many by design — one sale
 * item may draw on multiple künyes and one künye may be drawn on by multiple sale items over time.
 *
 * <p>Quantity/unit are fixed at creation and never mutated. {@code confirmedAt} is preserved even
 * after a {@link HksKunyeAllocationStatus#REVERSED} transition, so a reversal never erases the
 * historical fact that the allocation was once confirmed.</p>
 */
@Entity
@Table(name = "hks_kunye_allocations")
public class HksKunyeAllocation {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sale_item_id", nullable = false, updatable = false)
    private SaleItem saleItem;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "kunye_id", nullable = false, updatable = false)
    private HksKunye kunye;
    @Column(name = "allocated_quantity", nullable = false, precision = 19, scale = 3, updatable = false)
    private BigDecimal allocatedQuantity;
    @Enumerated(EnumType.STRING) @Column(name = "allocated_unit", nullable = false, length = 20, updatable = false)
    private UnitOfMeasure allocatedUnit;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private HksKunyeAllocationStatus status;
    @Column(name = "review_reason", length = 500) private String reviewReason;
    @Column(name = "confirmed_at") private Instant confirmedAt;
    @Column(name = "released_at") private Instant releasedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "released_by_user_id") private AppUser releasedBy;
    @Column(name = "release_reason", length = 500) private String releaseReason;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
    private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksKunyeAllocation() {}

    public HksKunyeAllocation(Organization organization, HksAccount account, SaleItem saleItem, HksKunye kunye,
                              BigDecimal allocatedQuantity, UnitOfMeasure allocatedUnit, AppUser createdBy) {
        if (organization == null || account == null || saleItem == null || kunye == null || createdBy == null) {
            throw new IllegalArgumentException("HKS künye allocation requires organization, account, sale item, künye and creator");
        }
        UUID organizationId = organization.getId();
        if (!organizationId.equals(account.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS künye allocation tenant mismatch (account)");
        }
        if (!organizationId.equals(kunye.getOrganization().getId()) || !account.getId().equals(kunye.getAccount().getId())) {
            throw new IllegalArgumentException("HKS künye allocation tenant mismatch (künye)");
        }
        if (!organizationId.equals(saleItem.getSale().getOrganization().getId())) {
            throw new IllegalArgumentException("HKS künye allocation tenant mismatch (sale item)");
        }
        if (allocatedQuantity == null || allocatedQuantity.signum() <= 0) {
            throw new IllegalArgumentException("Allocated quantity must be positive");
        }
        if (allocatedUnit == null) {
            throw new IllegalArgumentException("Allocated unit is required");
        }
        this.organization = organization;
        this.account = account;
        this.saleItem = saleItem;
        this.kunye = kunye;
        this.allocatedQuantity = allocatedQuantity;
        this.allocatedUnit = allocatedUnit;
        this.status = HksKunyeAllocationStatus.RESERVED;
        this.createdBy = createdBy;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    /** Locks in a reservation once the underlying physical sale has actually been completed. */
    public void confirm(Instant now) {
        if (status != HksKunyeAllocationStatus.RESERVED) {
            throw new IllegalStateException("HKS künye allocation must be reserved to confirm");
        }
        status = HksKunyeAllocationStatus.CONFIRMED;
        confirmedAt = now;
    }

    /** Withdraws a not-yet-confirmed allocation. Idempotent: a no-op if already released or reversed. */
    public void release(AppUser actor, String reason, Instant now) {
        if (status == HksKunyeAllocationStatus.RELEASED || status == HksKunyeAllocationStatus.REVERSED) return;
        if (status != HksKunyeAllocationStatus.RESERVED && status != HksKunyeAllocationStatus.REQUIRES_REVIEW) {
            throw new IllegalStateException("Only a reserved or under-review allocation can be released; a confirmed allocation must be reversed instead");
        }
        String cleanedReason = require(reason, "Release reason");
        status = HksKunyeAllocationStatus.RELEASED;
        releasedBy = actor;
        releasedAt = now;
        releaseReason = cleanedReason;
    }

    /** Compensates a confirmed allocation. Idempotent: a no-op if already reversed. */
    public void reverse(AppUser actor, String reason, Instant now) {
        if (status == HksKunyeAllocationStatus.REVERSED) return;
        if (status != HksKunyeAllocationStatus.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed allocation can be reversed");
        }
        String cleanedReason = require(reason, "Reversal reason");
        status = HksKunyeAllocationStatus.REVERSED;
        releasedBy = actor;
        releasedAt = now;
        releaseReason = cleanedReason;
    }

    public void flagForReview(String reason) {
        if (status != HksKunyeAllocationStatus.RESERVED) {
            throw new IllegalStateException("Only a reserved allocation can be flagged for review");
        }
        status = HksKunyeAllocationStatus.REQUIRES_REVIEW;
        reviewReason = require(reason, "Review reason");
    }

    public void resolveReview() {
        if (status != HksKunyeAllocationStatus.REQUIRES_REVIEW) {
            throw new IllegalStateException("HKS künye allocation is not under review");
        }
        status = HksKunyeAllocationStatus.RESERVED;
    }

    private static String require(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required");
        return value.trim();
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public SaleItem getSaleItem() { return saleItem; }
    public HksKunye getKunye() { return kunye; }
    public BigDecimal getAllocatedQuantity() { return allocatedQuantity; }
    public UnitOfMeasure getAllocatedUnit() { return allocatedUnit; }
    public HksKunyeAllocationStatus getStatus() { return status; }
    public String getReviewReason() { return reviewReason; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public Instant getReleasedAt() { return releasedAt; }
    public AppUser getReleasedBy() { return releasedBy; }
    public String getReleaseReason() { return releaseReason; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
