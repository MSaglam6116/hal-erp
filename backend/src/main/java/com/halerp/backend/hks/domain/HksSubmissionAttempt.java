package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_submission_attempts")
public class HksSubmissionAttempt {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "notification_id", nullable = false, updatable = false)
    private HksNotification notification;
    @Column(name = "attempt_number", nullable = false, updatable = false) private int attemptNumber;
    @Column(name = "claim_token", nullable = false, updatable = false) private UUID claimToken;
    @Column(name = "worker_id", nullable = false, length = 160, updatable = false) private String workerId;
    @Column(name = "claimed_at", nullable = false, updatable = false) private Instant claimedAt;
    @Column(name = "lease_until", nullable = false) private Instant leaseUntil;
    @Column(name = "dispatch_started_at") private Instant dispatchStartedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Enumerated(EnumType.STRING) @Column(name = "delivery_certainty", nullable = false, length = 30)
    private HksDeliveryCertainty deliveryCertainty;
    @Enumerated(EnumType.STRING) @Column(name = "transport_outcome", length = 40)
    private HksSubmissionOutcome transportOutcome;
    @Column(name = "http_status") private Integer httpStatus;
    @Column(name = "remote_codes", length = 1000) private String remoteCodes;
    @Column(name = "response_hash", length = 64) private String responseHash;
    @Column(name = "returned_unique_id", length = 500) private String returnedUniqueId;
    @Column(name = "returned_kunye_no", length = 200) private String returnedKunyeNo;
    @Column(name = "returned_rusum_miktari", precision = 30, scale = 8) private BigDecimal returnedRusumMiktari;
    @Column(name = "retry_decision", length = 80) private String retryDecision;
    @Column(name = "failure_category", length = 80) private String failureCategory;
    @Column(name = "failure_code", length = 160) private String failureCode;

    protected HksSubmissionAttempt() {}
    public HksSubmissionAttempt(Organization organization, HksNotification notification, int attemptNumber,
            UUID claimToken, String workerId, Instant claimedAt, Instant leaseUntil) {
        if (!organization.getId().equals(notification.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS attempt tenant mismatch");
        }
        if (attemptNumber < 1 || claimToken == null || workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("HKS attempt claim metadata is invalid");
        }
        this.organization = organization;
        this.notification = notification;
        this.attemptNumber = attemptNumber;
        this.claimToken = claimToken;
        this.workerId = workerId.trim();
        this.claimedAt = claimedAt;
        this.leaseUntil = leaseUntil;
        this.deliveryCertainty = HksDeliveryCertainty.NOT_SENT;
    }
    public void markDispatchStarted(Instant now) {
        if (completedAt != null || dispatchStartedAt != null) throw new IllegalStateException("HKS dispatch is already marked");
        dispatchStartedAt = now;
    }
    public void complete(Instant now, HksDeliveryCertainty certainty, HksSubmissionOutcome outcome,
            Integer httpStatus, String remoteCodes, String responseHash, String returnedUniqueId,
            String returnedKunyeNo, BigDecimal returnedRusumMiktari, String retryDecision,
            String failureCategory, String failureCode) {
        if (completedAt != null) throw new IllegalStateException("HKS attempt is immutable after completion");
        this.completedAt = now;
        this.deliveryCertainty = certainty;
        this.transportOutcome = outcome;
        this.httpStatus = httpStatus;
        this.remoteCodes = clean(remoteCodes);
        this.responseHash = clean(responseHash);
        this.returnedUniqueId = clean(returnedUniqueId);
        this.returnedKunyeNo = clean(returnedKunyeNo);
        this.returnedRusumMiktari = returnedRusumMiktari;
        this.retryDecision = clean(retryDecision);
        this.failureCategory = clean(failureCategory);
        this.failureCode = clean(failureCode);
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksNotification getNotification() { return notification; }
    public int getAttemptNumber() { return attemptNumber; }
    public UUID getClaimToken() { return claimToken; }
    public String getWorkerId() { return workerId; }
    public Instant getClaimedAt() { return claimedAt; }
    public Instant getLeaseUntil() { return leaseUntil; }
    public Instant getDispatchStartedAt() { return dispatchStartedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public HksDeliveryCertainty getDeliveryCertainty() { return deliveryCertainty; }
    public HksSubmissionOutcome getTransportOutcome() { return transportOutcome; }
    public Integer getHttpStatus() { return httpStatus; }
    public String getRemoteCodes() { return remoteCodes; }
    public String getResponseHash() { return responseHash; }
    public String getReturnedUniqueId() { return returnedUniqueId; }
    public String getReturnedKunyeNo() { return returnedKunyeNo; }
    public BigDecimal getReturnedRusumMiktari() { return returnedRusumMiktari; }
    public String getRetryDecision() { return retryDecision; }
    public String getFailureCategory() { return failureCategory; }
    public String getFailureCode() { return failureCode; }
}
