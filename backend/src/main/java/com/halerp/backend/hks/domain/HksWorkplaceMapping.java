package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_workplace_mappings")
public class HksWorkplaceMapping {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @Column(name = "external_workplace_type", nullable = false, length = 80) private String externalWorkplaceType;
    @Column(name = "external_id", nullable = false, length = 200) private String externalId;
    @Column(name = "display_name_snapshot", length = 250) private String displayNameSnapshot;
    @Enumerated(EnumType.STRING) @Column(name = "verification_status", nullable = false, length = 30)
    private HksWorkplaceVerificationStatus verificationStatus;
    @Column(nullable = false) private boolean active;
    @Column(name = "verified_at") private Instant verifiedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "verified_by_user_id") private AppUser verifiedBy;
    @Enumerated(EnumType.STRING) @Column(name = "remote_verification_status", nullable = false, length = 30)
    private HksRemoteVerificationStatus remoteVerificationStatus;
    @Column(name = "remote_display_name_snapshot", length = 250) private String remoteDisplayNameSnapshot;
    @Column(name = "remotely_observed_at") private Instant remotelyObservedAt;
    @Column(name = "last_remote_verified_at") private Instant lastRemoteVerifiedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksWorkplaceMapping() {}
    public HksWorkplaceMapping(Organization organization, HksAccount account, Branch branch,
                               String externalWorkplaceType, String externalId, String displayNameSnapshot) {
        UUID organizationId = organization.getId();
        if (!organizationId.equals(account.getOrganization().getId())
                || !organizationId.equals(branch.getCompany().getOrganization().getId())) {
            throw new IllegalArgumentException("HKS mapping resources must belong to the same organization");
        }
        this.organization = organization;
        this.account = account;
        this.branch = branch;
        this.externalWorkplaceType = require(externalWorkplaceType, "External workplace type");
        this.externalId = require(externalId, "External workplace ID");
        this.displayNameSnapshot = trimToNull(displayNameSnapshot);
        this.verificationStatus = HksWorkplaceVerificationStatus.UNVERIFIED;
        this.remoteVerificationStatus = HksRemoteVerificationStatus.NOT_CHECKED;
        this.active = false;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void approveAndActivate(AppUser actor, Instant now) {
        this.verificationStatus = HksWorkplaceVerificationStatus.APPROVED;
        this.verifiedBy = actor;
        this.verifiedAt = now;
        this.active = true;
    }
    public void deactivate() { this.active = false; }
    public void recordRemoteVerification(boolean observed, String remoteDisplayName, Instant now) {
        this.lastRemoteVerifiedAt = now;
        if (!observed) {
            this.remoteVerificationStatus = HksRemoteVerificationStatus.MISSING;
            return;
        }
        String cleanRemoteName = trimToNull(remoteDisplayName);
        this.remotelyObservedAt = now;
        this.remoteDisplayNameSnapshot = cleanRemoteName;
        this.remoteVerificationStatus = displayNameSnapshot != null && cleanRemoteName != null
                && !displayNameSnapshot.equals(cleanRemoteName)
                ? HksRemoteVerificationStatus.CHANGED : HksRemoteVerificationStatus.OBSERVED;
    }
    public void requireRemoteReview() { this.remoteVerificationStatus = HksRemoteVerificationStatus.REQUIRES_REVIEW; }
    private static String require(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required");
        return value.trim();
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public Branch getBranch() { return branch; }
    public String getExternalWorkplaceType() { return externalWorkplaceType; }
    public String getExternalId() { return externalId; }
    public String getDisplayNameSnapshot() { return displayNameSnapshot; }
    public HksWorkplaceVerificationStatus getVerificationStatus() { return verificationStatus; }
    public boolean isActive() { return active; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public AppUser getVerifiedBy() { return verifiedBy; }
    public HksRemoteVerificationStatus getRemoteVerificationStatus() { return remoteVerificationStatus; }
    public String getRemoteDisplayNameSnapshot() { return remoteDisplayNameSnapshot; }
    public Instant getRemotelyObservedAt() { return remotelyObservedAt; }
    public Instant getLastRemoteVerifiedAt() { return lastRemoteVerifiedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
