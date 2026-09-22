package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_notifications")
public class HksNotification {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false) private Branch branch;
    @Enumerated(EnumType.STRING) @Column(name = "source_type", nullable = false, length = 40)
    private HksNotificationSourceType sourceType;
    @Column(name = "source_id", nullable = false) private UUID sourceId;
    @Column(name = "command_version", nullable = false) private int commandVersion;
    @Column(name = "business_command_key", nullable = false, length = 64, updatable = false)
    private String businessCommandKey;
    @Column(name = "payload_hash", nullable = false, length = 64, updatable = false) private String payloadHash;
    @Column(name = "mapping_snapshot_hash", nullable = false, length = 64, updatable = false)
    private String mappingSnapshotHash;
    @Column(name = "payload_schema_version", nullable = false, updatable = false) private short payloadSchemaVersion;
    @Column(name = "payload_ciphertext", nullable = false, updatable = false) private byte[] payloadCiphertext;
    @Column(name = "payload_nonce", nullable = false, updatable = false) private byte[] payloadNonce;
    @Column(name = "payload_format_version", nullable = false, updatable = false) private short payloadFormatVersion;
    @Column(name = "payload_key_version", nullable = false, updatable = false) private int payloadKeyVersion;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_mapping_id", updatable = false)
    private HksProductMapping productMapping;
    @Column(name = "product_mapping_version", updatable = false) private Long productMappingVersion;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "workplace_mapping_id", updatable = false)
    private HksWorkplaceMapping workplaceMapping;
    @Column(name = "workplace_mapping_version", updatable = false) private Long workplaceMappingVersion;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "predecessor_notification_id", updatable = false)
    private HksNotification predecessor;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40) private HksNotificationStatus status;
    @Column(name = "attempt_count", nullable = false) private int attemptCount;
    @Column(name = "next_attempt_at") private Instant nextAttemptAt;
    @Column(name = "claim_token") private UUID claimToken;
    @Column(name = "claimed_by", length = 160) private String claimedBy;
    @Column(name = "claimed_at") private Instant claimedAt;
    @Column(name = "lease_until") private Instant leaseUntil;
    @Column(name = "last_error_category", length = 80) private String lastErrorCategory;
    @Column(name = "last_error_code", length = 160) private String lastErrorCode;
    @Column(name = "last_review_reason_hash", length = 64) private String lastReviewReasonHash;
    @Column(name = "confirmed_at") private Instant confirmedAt;
    @Column(name = "returned_unique_id", length = 500) private String returnedUniqueId;
    @Column(name = "returned_kunye_no", length = 200) private String returnedKunyeNo;
    @Column(name = "returned_rusum_miktari", precision = 30, scale = 8) private BigDecimal returnedRusumMiktari;
    @Column(name = "response_hash", length = 64) private String responseHash;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
    private AppUser createdBy;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "approved_by_user_id") private AppUser approvedBy;
    @Column(name = "approved_at") private Instant approvedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "cancelled_by_user_id") private AppUser cancelledBy;
    @Column(name = "cancelled_at") private Instant cancelledAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksNotification() {}

    public HksNotification(Organization organization, HksAccount account, Branch branch,
            HksNotificationSourceType sourceType, UUID sourceId, int commandVersion,
            String businessCommandKey, String payloadHash, String mappingSnapshotHash,
            short payloadSchemaVersion, EncryptedHksSubmissionPayload encrypted,
            HksProductMapping productMapping, HksWorkplaceMapping workplaceMapping,
            HksNotification predecessor, AppUser createdBy) {
        if (organization == null || account == null || branch == null || createdBy == null
                || !organization.getId().equals(account.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS notification tenant context is invalid");
        }
        if (branch != null && !organization.getId().equals(branch.getCompany().getOrganization().getId())) {
            throw new IllegalArgumentException("HKS notification branch tenant mismatch");
        }
        if (sourceType == null || sourceId == null || commandVersion < 1) {
            throw new IllegalArgumentException("HKS notification source identity is required");
        }
        this.organization = organization;
        this.account = account;
        this.branch = branch;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.commandVersion = commandVersion;
        this.businessCommandKey = hash(businessCommandKey);
        this.payloadHash = hash(payloadHash);
        this.mappingSnapshotHash = hash(mappingSnapshotHash);
        this.payloadSchemaVersion = payloadSchemaVersion;
        this.payloadCiphertext = encrypted.ciphertext();
        this.payloadNonce = encrypted.nonce();
        this.payloadFormatVersion = encrypted.formatVersion();
        this.payloadKeyVersion = encrypted.keyVersion();
        this.productMapping = productMapping;
        this.productMappingVersion = productMapping == null ? null : productMapping.getVersion();
        this.workplaceMapping = workplaceMapping;
        this.workplaceMappingVersion = workplaceMapping == null ? null : workplaceMapping.getVersion();
        this.predecessor = predecessor;
        if (productMapping != null && (!organization.getId().equals(productMapping.getOrganization().getId())
                || !account.getId().equals(productMapping.getAccount().getId()))) {
            throw new IllegalArgumentException("HKS product mapping tenant mismatch");
        }
        if (workplaceMapping != null && (!organization.getId().equals(workplaceMapping.getOrganization().getId())
                || !account.getId().equals(workplaceMapping.getAccount().getId())
                || !branch.getId().equals(workplaceMapping.getBranch().getId()))) {
            throw new IllegalArgumentException("HKS workplace mapping scope mismatch");
        }
        if (predecessor != null && (!organization.getId().equals(predecessor.getOrganization().getId())
                || !account.getId().equals(predecessor.getAccount().getId()))) {
            throw new IllegalArgumentException("HKS predecessor scope mismatch");
        }
        this.createdBy = createdBy;
        this.status = HksNotificationStatus.DRAFT;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void approve(AppUser actor, Instant now) {
        require(HksNotificationStatus.DRAFT);
        approvedBy = actor;
        approvedAt = now;
        status = HksNotificationStatus.READY;
        nextAttemptAt = now;
    }

    public void cancelBeforeSend(AppUser actor, Instant now) {
        if ((status != HksNotificationStatus.DRAFT && status != HksNotificationStatus.READY)
                || attemptCount != 0 || claimToken != null) {
            throw new IllegalStateException("Only an unsent HKS command can be cancelled");
        }
        cancelledBy = actor;
        cancelledAt = now;
        status = HksNotificationStatus.CANCELLED_BEFORE_SEND;
        nextAttemptAt = null;
    }

    public void claim(String workerId, UUID token, Instant now, Duration leaseDuration) {
        if (status != HksNotificationStatus.READY && status != HksNotificationStatus.RETRY_WAIT) {
            throw new IllegalStateException("HKS notification is not eligible for claim");
        }
        status = HksNotificationStatus.SENDING;
        attemptCount++;
        claimToken = token;
        claimedBy = requireText(workerId, "Worker ID");
        claimedAt = now;
        leaseUntil = now.plus(leaseDuration);
        nextAttemptAt = null;
    }

    public void retryWait(String category, String code, Instant nextAttempt) {
        require(HksNotificationStatus.SENDING);
        status = HksNotificationStatus.RETRY_WAIT;
        lastErrorCategory = clean(category);
        lastErrorCode = clean(code);
        nextAttemptAt = nextAttempt;
        clearClaim();
    }

    public void confirmed(Instant now, String uniqueId, String kunyeNo, BigDecimal rusum,
                          String responseHash) {
        if (status != HksNotificationStatus.SENDING && status != HksNotificationStatus.UNKNOWN_OUTCOME) {
            throw new IllegalStateException("HKS notification cannot be confirmed from its current state");
        }
        status = HksNotificationStatus.CONFIRMED;
        confirmedAt = now;
        returnedUniqueId = clean(uniqueId);
        returnedKunyeNo = clean(kunyeNo);
        returnedRusumMiktari = rusum;
        this.responseHash = clean(responseHash);
        lastErrorCategory = null;
        lastErrorCode = null;
        nextAttemptAt = null;
        clearClaim();
    }

    public void failedFinal(String category, String code) {
        require(HksNotificationStatus.SENDING);
        status = HksNotificationStatus.FAILED_FINAL;
        lastErrorCategory = clean(category);
        lastErrorCode = clean(code);
        nextAttemptAt = null;
        clearClaim();
    }

    public void unknownOutcome(String category, String code) {
        require(HksNotificationStatus.SENDING);
        status = HksNotificationStatus.UNKNOWN_OUTCOME;
        lastErrorCategory = clean(category);
        lastErrorCode = clean(code);
        nextAttemptAt = null;
        clearClaim();
    }

    public void requiresReview(String category, String code, String reasonHash) {
        if (status != HksNotificationStatus.SENDING && status != HksNotificationStatus.UNKNOWN_OUTCOME
                && status != HksNotificationStatus.FAILED_FINAL && status != HksNotificationStatus.REQUIRES_REVIEW) {
            throw new IllegalStateException("HKS notification cannot enter review from its current state");
        }
        status = HksNotificationStatus.REQUIRES_REVIEW;
        lastErrorCategory = clean(category);
        lastErrorCode = clean(code);
        lastReviewReasonHash = reasonHash == null ? null : hash(reasonHash);
        nextAttemptAt = null;
        clearClaim();
    }

    public void approveProvenSafeRetry(AppUser actor, Instant now, String reasonHash) {
        if (status != HksNotificationStatus.FAILED_FINAL && status != HksNotificationStatus.REQUIRES_REVIEW) {
            throw new IllegalStateException("HKS notification is not eligible for manual retry");
        }
        approvedBy = actor;
        approvedAt = now;
        lastReviewReasonHash = hash(reasonHash);
        status = HksNotificationStatus.READY;
        nextAttemptAt = now;
        clearClaim();
    }

    public void recoverBeforeDispatch(Instant now) {
        require(HksNotificationStatus.SENDING);
        status = HksNotificationStatus.RETRY_WAIT;
        lastErrorCategory = HksSubmissionOutcome.WORKER_CRASH.name();
        nextAttemptAt = now;
        clearClaim();
    }

    private void clearClaim() { claimToken = null; claimedBy = null; claimedAt = null; leaseUntil = null; }
    private void require(HksNotificationStatus expected) {
        if (status != expected) throw new IllegalStateException("HKS notification must be " + expected);
    }
    private static String hash(String value) {
        if (value == null || !value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("A SHA-256 hash is required");
        return value;
    }
    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required");
        return value.trim();
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public Branch getBranch() { return branch; }
    public HksNotificationSourceType getSourceType() { return sourceType; }
    public UUID getSourceId() { return sourceId; }
    public int getCommandVersion() { return commandVersion; }
    public String getBusinessCommandKey() { return businessCommandKey; }
    public String getPayloadHash() { return payloadHash; }
    public String getMappingSnapshotHash() { return mappingSnapshotHash; }
    public short getPayloadSchemaVersion() { return payloadSchemaVersion; }
    public EncryptedHksSubmissionPayload encryptedPayload() {
        return new EncryptedHksSubmissionPayload(payloadCiphertext, payloadNonce, payloadFormatVersion, payloadKeyVersion);
    }
    public int getPayloadKeyVersion() { return payloadKeyVersion; }
    public HksProductMapping getProductMapping() { return productMapping; }
    public Long getProductMappingVersion() { return productMappingVersion; }
    public HksWorkplaceMapping getWorkplaceMapping() { return workplaceMapping; }
    public Long getWorkplaceMappingVersion() { return workplaceMappingVersion; }
    public HksNotification getPredecessor() { return predecessor; }
    public HksNotificationStatus getStatus() { return status; }
    public int getAttemptCount() { return attemptCount; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public UUID getClaimToken() { return claimToken; }
    public String getClaimedBy() { return claimedBy; }
    public Instant getClaimedAt() { return claimedAt; }
    public Instant getLeaseUntil() { return leaseUntil; }
    public String getLastErrorCategory() { return lastErrorCategory; }
    public String getLastErrorCode() { return lastErrorCode; }
    public String getLastReviewReasonHash() { return lastReviewReasonHash; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public String getReturnedUniqueId() { return returnedUniqueId; }
    public String getReturnedKunyeNo() { return returnedKunyeNo; }
    public BigDecimal getReturnedRusumMiktari() { return returnedRusumMiktari; }
    public String getResponseHash() { return responseHash; }
    public AppUser getCreatedBy() { return createdBy; }
    public AppUser getApprovedBy() { return approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public AppUser getCancelledBy() { return cancelledBy; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
