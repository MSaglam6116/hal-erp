package com.halerp.backend.hks.domain;

import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Tenant-safe, quantity-aware coverage link between one physical {@link Lot} and one regulatory
 * {@link HksKunye}. A distinct aggregate from both: it describes provenance coverage only and
 * never posts stock, creates inventory/financial movements, or completes a receipt. Many-to-many
 * by design — one lot may be covered by multiple künyes and one künye may cover multiple lots.
 *
 * <p>Quantity/unit are fixed at creation. Corrections never mutate an existing row in place: the
 * old row transitions to {@link HksLotAssociationStatus#CORRECTED} and a new row is created that
 * points back to it via {@link #corrects}, preserving full historical provenance.</p>
 */
@Entity
@Table(name = "hks_lot_associations")
public class HksLotAssociation {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "kunye_id", nullable = false, updatable = false)
    private HksKunye kunye;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "lot_id", nullable = false, updatable = false)
    private Lot lot;
    @Column(name = "associated_quantity", nullable = false, precision = 19, scale = 3, updatable = false)
    private BigDecimal associatedQuantity;
    @Enumerated(EnumType.STRING) @Column(name = "associated_unit", nullable = false, length = 20, updatable = false)
    private UnitOfMeasure associatedUnit;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private HksLotAssociationStatus status;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "corrects_association_id", updatable = false)
    private HksLotAssociation corrects;
    @Column(name = "released_at") private Instant releasedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "released_by_user_id") private AppUser releasedBy;
    @Column(name = "release_reason", length = 500) private String releaseReason;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
    private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksLotAssociation() {}

    public HksLotAssociation(Organization organization, HksAccount account, HksKunye kunye, Lot lot,
                             BigDecimal associatedQuantity, UnitOfMeasure associatedUnit,
                             HksLotAssociation corrects, AppUser createdBy) {
        if (organization == null || account == null || kunye == null || lot == null || createdBy == null) {
            throw new IllegalArgumentException("HKS lot association requires organization, account, künye, lot and creator");
        }
        UUID organizationId = organization.getId();
        if (!organizationId.equals(account.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS lot association tenant mismatch (account)");
        }
        if (!organizationId.equals(kunye.getOrganization().getId()) || !account.getId().equals(kunye.getAccount().getId())) {
            throw new IllegalArgumentException("HKS lot association tenant mismatch (künye)");
        }
        if (!organizationId.equals(lot.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS lot association tenant mismatch (lot)");
        }
        if (corrects != null && (!organizationId.equals(corrects.getOrganization().getId())
                || !kunye.getId().equals(corrects.getKunye().getId()) || !lot.getId().equals(corrects.getLot().getId()))) {
            throw new IllegalArgumentException("HKS lot association correction must reference the same künye and lot");
        }
        if (associatedQuantity == null || associatedQuantity.signum() <= 0) {
            throw new IllegalArgumentException("Associated quantity must be positive");
        }
        if (associatedUnit == null) {
            throw new IllegalArgumentException("Associated unit is required");
        }
        this.organization = organization;
        this.account = account;
        this.kunye = kunye;
        this.lot = lot;
        this.associatedQuantity = associatedQuantity;
        this.associatedUnit = associatedUnit;
        this.status = HksLotAssociationStatus.ACTIVE;
        this.corrects = corrects;
        this.createdBy = createdBy;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    /** Withdraws this association without creating a replacement. Terminal; the row is preserved as history. */
    public void release(AppUser actor, String reason, Instant now) {
        requireActive();
        String cleanedReason = require(reason, "Release reason");
        this.status = HksLotAssociationStatus.RELEASED;
        this.releasedBy = actor;
        this.releasedAt = now;
        this.releaseReason = cleanedReason;
    }

    /** Marks this association as superseded by a correcting association. Terminal; never mutated back to active. */
    public void supersedeWithCorrection(AppUser actor, String reason, Instant now) {
        requireActive();
        String cleanedReason = require(reason, "Correction reason");
        this.status = HksLotAssociationStatus.CORRECTED;
        this.releasedBy = actor;
        this.releasedAt = now;
        this.releaseReason = cleanedReason;
    }

    private void requireActive() {
        if (status != HksLotAssociationStatus.ACTIVE) {
            throw new IllegalStateException("HKS lot association must be active");
        }
    }

    private static String require(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required");
        return value.trim();
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public HksKunye getKunye() { return kunye; }
    public Lot getLot() { return lot; }
    public BigDecimal getAssociatedQuantity() { return associatedQuantity; }
    public UnitOfMeasure getAssociatedUnit() { return associatedUnit; }
    public HksLotAssociationStatus getStatus() { return status; }
    public HksLotAssociation getCorrects() { return corrects; }
    public Instant getReleasedAt() { return releasedAt; }
    public AppUser getReleasedBy() { return releasedBy; }
    public String getReleaseReason() { return releaseReason; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
