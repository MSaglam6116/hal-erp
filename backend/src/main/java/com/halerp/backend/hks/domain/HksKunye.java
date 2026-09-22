package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Stable local identity for one remote regulatory künye within one tenant/HKS account.
 * Distinct from HAL's physical {@code Lot}: this aggregate owns regulatory identity and
 * provenance only, never inventory or financial state. Association to physical lots and
 * sale allocation are future aggregates ({@code HksLotAssociation}, {@code HksKunyeAllocation}),
 * not modeled here.
 */
@Entity
@Table(name = "hks_kunyes")
public class HksKunye {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private HksAccount account;
    @Column(name = "external_kunye_no", nullable = false, length = 200, updatable = false) private String externalKunyeNo;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private HksKunyeStatus status;
    @Column(name = "remote_unique_id", length = 500) private String remoteUniqueId;
    @Column(name = "unique_id_conflict", nullable = false) private boolean uniqueIdConflict;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "discovery_observation_id")
    private HksIncomingObservation discoveryObservation;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "source_notification_id")
    private HksNotification sourceNotification;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "reference_kunye_id") private HksKunye referenceKunye;
    @Column(name = "reference_external_kunye_no", length = 200) private String referenceExternalKunyeNo;
    @Column(name = "product_external_id", length = 200) private String productExternalId;
    @Column(name = "variety_external_id", length = 200) private String varietyExternalId;
    @Column(name = "quantity_unit_external_id", length = 200) private String quantityUnitExternalId;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_mapping_id") private HksProductMapping productMapping;
    @Column(name = "initial_quantity", precision = 30, scale = 12) private BigDecimal initialQuantity;
    @Column(name = "review_reason", length = 500) private String reviewReason;
    @Column(name = "source_operation", length = 120) private String sourceOperation;
    @Column(name = "first_observed_at", nullable = false, updatable = false) private Instant firstObservedAt;
    @Column(name = "last_observed_at", nullable = false) private Instant lastObservedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksKunye() {}

    public HksKunye(Organization organization, HksAccount account, String externalKunyeNo,
                    String sourceOperation, Instant observedAt) {
        if (organization == null || account == null || !organization.getId().equals(account.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS künye tenant context is invalid");
        }
        if (observedAt == null) throw new IllegalArgumentException("Observed time is required");
        this.organization = organization;
        this.account = account;
        this.externalKunyeNo = requireKunyeNo(externalKunyeNo);
        this.status = HksKunyeStatus.DISCOVERED;
        this.sourceOperation = clean(sourceOperation);
        this.firstObservedAt = observedAt;
        this.lastObservedAt = observedAt;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    /** Append discovery/drift evidence from an immutable HKS read observation. Never overwrites conflicting evidence silently. */
    public void recordObservation(HksIncomingObservation observation) {
        requireSameTenant(observation.getOrganization().getId(), observation.getAccount().getId());
        String observedNo = requireKunyeNo(observation.getExternalKunyeNo());
        if (!observedNo.equals(externalKunyeNo)) {
            throw new IllegalArgumentException("Observation künye number does not match this künye");
        }
        if (discoveryObservation == null) discoveryObservation = observation;
        sourceOperation = clean(observation.getSourceOperation());
        advanceObservedAt(observation.getObservedAt());
        boolean conflict = false;
        conflict |= reconcileRemoteUniqueId(observation.getRemoteUniqueId());
        conflict |= !sameOrFirstWrite(productExternalId, observation.getProductExternalId(), v -> productExternalId = v);
        conflict |= !sameOrFirstWrite(varietyExternalId, observation.getVarietyExternalId(), v -> varietyExternalId = v);
        conflict |= !sameOrFirstWrite(quantityUnitExternalId, observation.getQuantityUnitExternalId(), v -> quantityUnitExternalId = v);
        conflict |= !reconcileQuantity(observation.getDeclaredQuantity());
        if (conflict) flagReview("Conflicting remote identity or regulatory quantity observed for this künye");
    }

    /** Materialize/confirm evidence from a confirmed Phase 4 write response. */
    public void recordNotificationConfirmation(HksNotification notification) {
        requireSameTenant(notification.getOrganization().getId(), notification.getAccount().getId());
        if (notification.getStatus() != HksNotificationStatus.CONFIRMED) {
            throw new IllegalArgumentException("HKS notification is not confirmed");
        }
        String returnedNo = requireKunyeNo(notification.getReturnedKunyeNo());
        if (!returnedNo.equals(externalKunyeNo)) {
            throw new IllegalArgumentException("Confirmed notification künye number does not match this künye");
        }
        if (sourceNotification == null) sourceNotification = notification;
        if (notification.getConfirmedAt() != null) advanceObservedAt(notification.getConfirmedAt());
        if (reconcileRemoteUniqueId(notification.getReturnedUniqueId())) {
            flagReview("Conflicting remote UniqueId returned on notification confirmation");
        }
    }

    /** Links a resolved or unresolved reference künye. Rejects a direct self-reference; flags divergence rather than overwriting. */
    public void linkReference(HksKunye reference, String rawReferenceExternalKunyeNo) {
        if (reference != null && reference.getId() != null && id != null && reference.getId().equals(id)) {
            throw new IllegalArgumentException("A künye cannot reference itself");
        }
        if (reference != null) {
            requireSameTenant(reference.getOrganization().getId(), reference.getAccount().getId());
            if (referenceKunye == null) {
                referenceKunye = reference;
                referenceExternalKunyeNo = reference.getExternalKunyeNo();
                return;
            }
            if (!referenceKunye.getId().equals(reference.getId())) {
                flagReview("Conflicting resolved reference künye observed");
            }
            return;
        }
        String cleanedRaw = clean(rawReferenceExternalKunyeNo);
        if (cleanedRaw == null) return;
        if (referenceExternalKunyeNo == null) { referenceExternalKunyeNo = cleanedRaw; return; }
        if (!referenceExternalKunyeNo.equals(cleanedRaw) && referenceKunye == null) {
            flagReview("Conflicting unresolved reference künye number observed");
        }
    }

    /** Explicit operator resolution: DISCOVERED or REQUIRES_REVIEW to VERIFIED. Does not erase prior conflict evidence beyond the flag itself. */
    public void verify() {
        if (status != HksKunyeStatus.DISCOVERED && status != HksKunyeStatus.REQUIRES_REVIEW) {
            throw new IllegalStateException("HKS künye must be discovered or under review to verify");
        }
        status = HksKunyeStatus.VERIFIED;
        reviewReason = null;
    }

    public void activate() {
        if (status != HksKunyeStatus.VERIFIED) throw new IllegalStateException("HKS künye must be verified to activate");
        status = HksKunyeStatus.ACTIVE;
    }

    public void exhaust() {
        if (status != HksKunyeStatus.ACTIVE) throw new IllegalStateException("HKS künye must be active to exhaust");
        status = HksKunyeStatus.EXHAUSTED;
    }

    public void supersede() {
        if (status != HksKunyeStatus.ACTIVE && status != HksKunyeStatus.VERIFIED) {
            throw new IllegalStateException("HKS künye must be verified or active to be superseded");
        }
        status = HksKunyeStatus.SUPERSEDED;
    }

    public void flagReview(String reason) {
        status = HksKunyeStatus.REQUIRES_REVIEW;
        reviewReason = require(reason, "Review reason");
    }

    /**
     * Null-safe by construction: a missing organization/account identity on either side is treated
     * as a mismatch (never a match), so it can only ever reject evidence, never bypass tenant
     * isolation or throw an unrelated NullPointerException.
     */
    private void requireSameTenant(UUID otherOrganizationId, UUID otherAccountId) {
        UUID thisOrganizationId = organization.getId();
        UUID thisAccountId = account.getId();
        boolean sameTenant = thisOrganizationId != null && thisAccountId != null
                && thisOrganizationId.equals(otherOrganizationId) && thisAccountId.equals(otherAccountId);
        if (!sameTenant) {
            throw new IllegalArgumentException("HKS künye evidence tenant mismatch");
        }
    }

    private void advanceObservedAt(Instant observedAt) {
        if (observedAt != null && observedAt.isAfter(lastObservedAt)) lastObservedAt = observedAt;
    }

    /** Returns true if a candidate remote UniqueId conflicts with an already-established one. First observation wins; UniqueId is opaque correlation evidence, never re-derived. */
    private boolean reconcileRemoteUniqueId(String candidate) {
        String cleaned = clean(candidate);
        if (cleaned == null) return false;
        if (remoteUniqueId == null) { remoteUniqueId = cleaned; return false; }
        if (!remoteUniqueId.equals(cleaned)) { uniqueIdConflict = true; return true; }
        return false;
    }

    /**
     * First observation to report a declared quantity establishes {@code initialQuantity}; later
     * observations must match numerically (scale-insensitive) or the künye is flagged for review.
     * Never overwritten and never inferred from physical stock or allocation state.
     */
    private boolean reconcileQuantity(BigDecimal candidate) {
        if (candidate == null) return true;
        if (initialQuantity == null) { initialQuantity = candidate; return true; }
        return initialQuantity.compareTo(candidate) == 0;
    }

    private interface FieldWriter { void write(String value); }
    private static boolean sameOrFirstWrite(String current, String candidate, FieldWriter writer) {
        String cleaned = clean(candidate);
        if (cleaned == null) return true;
        if (current == null) { writer.write(cleaned); return true; }
        return current.equals(cleaned);
    }

    private static String requireKunyeNo(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("External künye number is required");
        return value.trim();
    }
    private static String require(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required");
        return value.trim();
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public String getExternalKunyeNo() { return externalKunyeNo; }
    public HksKunyeStatus getStatus() { return status; }
    public String getRemoteUniqueId() { return remoteUniqueId; }
    public boolean isUniqueIdConflict() { return uniqueIdConflict; }
    public HksIncomingObservation getDiscoveryObservation() { return discoveryObservation; }
    public HksNotification getSourceNotification() { return sourceNotification; }
    public HksKunye getReferenceKunye() { return referenceKunye; }
    public String getReferenceExternalKunyeNo() { return referenceExternalKunyeNo; }
    public String getProductExternalId() { return productExternalId; }
    public String getVarietyExternalId() { return varietyExternalId; }
    public String getQuantityUnitExternalId() { return quantityUnitExternalId; }
    public HksProductMapping getProductMapping() { return productMapping; }
    public void setProductMapping(HksProductMapping productMapping) {
        if (productMapping != null) requireSameTenant(productMapping.getOrganization().getId(), productMapping.getAccount().getId());
        this.productMapping = productMapping;
    }
    public BigDecimal getInitialQuantity() { return initialQuantity; }
    public String getReviewReason() { return reviewReason; }
    public String getSourceOperation() { return sourceOperation; }
    public Instant getFirstObservedAt() { return firstObservedAt; }
    public Instant getLastObservedAt() { return lastObservedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
