package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_reference_sync_states")
public class HksReferenceSyncState {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private HksAccount account;
    @Column(nullable = false, length = 80) private String dataset;
    @Column(name = "criteria_key", nullable = false, length = 500) private String criteriaKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private HksReferenceSyncStatus status;
    @Column(name = "last_attempt_at") private Instant lastAttemptAt;
    @Column(name = "last_successful_sync_at") private Instant lastSuccessfulSyncAt;
    @Column(name = "last_failure_category", length = 60) private String lastFailureCategory;
    @Column(name = "last_remote_error_code", length = 100) private String lastRemoteErrorCode;
    @Column(name = "cached_entry_count", nullable = false) private int cachedEntryCount;
    @Version @Column(nullable = false) private long version;

    protected HksReferenceSyncState() {}
    public HksReferenceSyncState(Organization organization, HksAccount account, String dataset, String criteriaKey) {
        if (!organization.getId().equals(account.getOrganization().getId())) throw new IllegalArgumentException("HKS sync tenant mismatch");
        this.organization = organization;
        this.account = account;
        this.dataset = dataset;
        this.criteriaKey = criteriaKey;
        this.status = HksReferenceSyncStatus.NEVER_SYNCED;
    }
    public void success(Instant now, int count) {
        status = HksReferenceSyncStatus.FRESH;
        lastAttemptAt = now;
        lastSuccessfulSyncAt = now;
        lastFailureCategory = null;
        lastRemoteErrorCode = null;
        cachedEntryCount = count;
    }
    public void failure(Instant now, String category, String code) {
        status = lastSuccessfulSyncAt == null ? HksReferenceSyncStatus.SYNC_FAILED : HksReferenceSyncStatus.STALE;
        lastAttemptAt = now;
        lastFailureCategory = category;
        lastRemoteErrorCode = code;
    }
    public UUID getId() { return id; }
    public HksAccount getAccount() { return account; }
    public String getDataset() { return dataset; }
    public String getCriteriaKey() { return criteriaKey; }
    public HksReferenceSyncStatus getStatus() { return status; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getLastSuccessfulSyncAt() { return lastSuccessfulSyncAt; }
    public String getLastFailureCategory() { return lastFailureCategory; }
    public String getLastRemoteErrorCode() { return lastRemoteErrorCode; }
    public int getCachedEntryCount() { return cachedEntryCount; }
}
