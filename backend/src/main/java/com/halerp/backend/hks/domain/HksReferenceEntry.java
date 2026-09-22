package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_reference_entries")
public class HksReferenceEntry {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private HksAccount account;
    @Column(nullable = false, length = 80) private String dataset;
    @Column(name = "external_id", nullable = false, length = 200) private String externalId;
    @Column(name = "parent_external_id", nullable = false, length = 200) private String parentExternalId;
    @Column(length = 200) private String code;
    @Column(name = "display_name", length = 500) private String displayName;
    @Column(name = "attributes_snapshot", nullable = false, columnDefinition = "text") private String attributesSnapshot;
    @Column(name = "source_operation", nullable = false, length = 120) private String sourceOperation;
    @Column(name = "content_hash", nullable = false, length = 64) private String contentHash;
    @Column(name = "first_seen_at", nullable = false, updatable = false) private Instant firstSeenAt;
    @Column(name = "last_seen_at", nullable = false) private Instant lastSeenAt;
    @Column(name = "currently_observed", nullable = false) private boolean currentlyObserved;
    @Version @Column(nullable = false) private long version;

    protected HksReferenceEntry() {}
    public HksReferenceEntry(Organization organization, HksAccount account, String dataset, String externalId,
                             String parentExternalId, String code, String displayName, String attributesSnapshot,
                             String sourceOperation, String contentHash, Instant now) {
        if (!organization.getId().equals(account.getOrganization().getId())) throw new IllegalArgumentException("HKS reference tenant mismatch");
        this.organization = organization;
        this.account = account;
        this.dataset = require(dataset);
        this.externalId = require(externalId);
        this.parentExternalId = parentExternalId == null ? "" : parentExternalId;
        update(code, displayName, attributesSnapshot, sourceOperation, contentHash, now);
        this.firstSeenAt = now;
    }
    public void observe(String code, String displayName, String attributesSnapshot, String sourceOperation,
                        String contentHash, Instant now) {
        update(code, displayName, attributesSnapshot, sourceOperation, contentHash, now);
    }
    public void markNotObserved() { this.currentlyObserved = false; }
    private void update(String code, String displayName, String attributesSnapshot, String sourceOperation,
                        String contentHash, Instant now) {
        this.code = trim(code);
        this.displayName = trim(displayName);
        this.attributesSnapshot = attributesSnapshot == null ? "" : attributesSnapshot;
        this.sourceOperation = require(sourceOperation);
        this.contentHash = require(contentHash);
        this.lastSeenAt = now;
        this.currentlyObserved = true;
    }
    private static String require(String value) { if (value == null || value.isBlank()) throw new IllegalArgumentException("Value is required"); return value.trim(); }
    private static String trim(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public String getDataset() { return dataset; }
    public String getExternalId() { return externalId; }
    public String getParentExternalId() { return parentExternalId; }
    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
    public String getAttributesSnapshot() { return attributesSnapshot; }
    public String getSourceOperation() { return sourceOperation; }
    public String getContentHash() { return contentHash; }
    public Instant getFirstSeenAt() { return firstSeenAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public boolean isCurrentlyObserved() { return currentlyObserved; }
}
