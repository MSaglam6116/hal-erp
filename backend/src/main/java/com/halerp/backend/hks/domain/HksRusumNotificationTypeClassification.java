package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * An operator-approved mapping from one {@code hks_reference_entries} row (dataset
 * {@code BILDIRIM_TURLERI}, i.e. one HKS bildirim type) to its hal rüsumu
 * {@link HksRusumTransactionClassification}, scoped like every other HKS mapping in this codebase
 * (see {@code HksProductMapping}, {@code HksWorkplaceMapping}) to one organization/account pair.
 *
 * <p>This mapping is never auto-populated: this codebase has not independently verified which
 * external bildirim-type identifiers HKS actually assigns to industrial-use, export, organic,
 * GAP-certified, producer-direct-retail or producer-organization bildirims, so a calculation for an
 * unmapped bildirim type fails closed to {@link HksRusumOutcome#NEEDS_REVIEW} rather than guessing
 * {@code TAXABLE} or any exemption.</p>
 */
@Entity
@Table(name = "hks_rusum_notification_type_classifications")
public class HksRusumNotificationTypeClassification {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private HksAccount account;
    @Column(name = "reference_external_id", nullable = false, length = 200, updatable = false) private String referenceExternalId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40) private HksRusumTransactionClassification classification;
    @Column(length = 500) private String notes;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
    private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksRusumNotificationTypeClassification() {}

    public HksRusumNotificationTypeClassification(Organization organization, HksAccount account,
            String referenceExternalId, HksRusumTransactionClassification classification, String notes, AppUser createdBy) {
        if (organization == null || account == null || createdBy == null) {
            throw new IllegalArgumentException("Organization, account and creator are required");
        }
        if (!organization.getId().equals(account.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS rüsum classification tenant mismatch");
        }
        if (referenceExternalId == null || referenceExternalId.isBlank()) {
            throw new IllegalArgumentException("Reference external ID is required");
        }
        if (classification == null) throw new IllegalArgumentException("Classification is required");
        this.organization = organization;
        this.account = account;
        this.referenceExternalId = referenceExternalId.trim();
        this.classification = classification;
        this.notes = notes == null || notes.isBlank() ? null : notes.trim();
        this.createdBy = createdBy;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public String getReferenceExternalId() { return referenceExternalId; }
    public HksRusumTransactionClassification getClassification() { return classification; }
    public String getNotes() { return notes; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
