package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_reconciliation_attempts")
public class HksReconciliationAttempt {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "notification_id", nullable = false, updatable = false)
    private HksNotification notification;
    @Column(name = "query_operation", nullable = false, length = 120, updatable = false) private String queryOperation;
    @Column(name = "criteria_hash", nullable = false, length = 64, updatable = false) private String criteriaHash;
    @Column(name = "result_count", updatable = false) private Integer resultCount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 60, updatable = false)
    private HksReconciliationDecision decision;
    @Column(name = "matched_identifier_hash", length = 64, updatable = false) private String matchedIdentifierHash;
    @Column(name = "safe_failure_category", length = 80, updatable = false) private String safeFailureCategory;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "requested_by_user_id", updatable = false) private AppUser requestedBy;
    @Column(name = "attempted_at", nullable = false, updatable = false) private Instant attemptedAt;

    protected HksReconciliationAttempt() {}
    public HksReconciliationAttempt(Organization organization, HksNotification notification,
            String queryOperation, String criteriaHash, Integer resultCount,
            HksReconciliationDecision decision, String matchedIdentifierHash,
            String safeFailureCategory, AppUser requestedBy, Instant attemptedAt) {
        this.organization = organization; this.notification = notification; this.queryOperation = queryOperation;
        this.criteriaHash = criteriaHash; this.resultCount = resultCount; this.decision = decision;
        this.matchedIdentifierHash = matchedIdentifierHash; this.safeFailureCategory = safeFailureCategory;
        this.requestedBy = requestedBy; this.attemptedAt = attemptedAt;
    }
    public UUID getId() { return id; }
    public String getQueryOperation() { return queryOperation; }
    public String getCriteriaHash() { return criteriaHash; }
    public HksReconciliationDecision getDecision() { return decision; }
    public Integer getResultCount() { return resultCount; }
    public String getMatchedIdentifierHash() { return matchedIdentifierHash; }
    public String getSafeFailureCategory() { return safeFailureCategory; }
    public Instant getAttemptedAt() { return attemptedAt; }
}
