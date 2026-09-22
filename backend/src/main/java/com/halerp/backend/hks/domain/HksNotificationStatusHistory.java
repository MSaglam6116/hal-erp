package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_notification_status_history")
public class HksNotificationStatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "notification_id", nullable = false, updatable = false)
    private HksNotification notification;
    @Enumerated(EnumType.STRING) @Column(name = "from_status", length = 40, updatable = false)
    private HksNotificationStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(name = "to_status", nullable = false, length = 40, updatable = false)
    private HksNotificationStatus toStatus;
    @Column(name = "reason_category", length = 80, updatable = false) private String reasonCategory;
    @Column(name = "reason_hash", length = 64, updatable = false) private String reasonHash;
    @Column(name = "attempt_number", updatable = false) private Integer attemptNumber;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "actor_user_id", updatable = false) private AppUser actor;
    @Column(name = "worker_id", length = 160, updatable = false) private String workerId;
    @Column(name = "occurred_at", nullable = false, updatable = false) private Instant occurredAt;

    protected HksNotificationStatusHistory() {}
    public HksNotificationStatusHistory(Organization organization, HksNotification notification,
            HksNotificationStatus fromStatus, HksNotificationStatus toStatus, String reasonCategory,
            String reasonHash, Integer attemptNumber, AppUser actor, String workerId, Instant occurredAt) {
        this.organization = organization; this.notification = notification; this.fromStatus = fromStatus;
        this.toStatus = toStatus; this.reasonCategory = clean(reasonCategory); this.reasonHash = clean(reasonHash);
        this.attemptNumber = attemptNumber; this.actor = actor; this.workerId = clean(workerId); this.occurredAt = occurredAt;
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public HksNotificationStatus getFromStatus() { return fromStatus; }
    public HksNotificationStatus getToStatus() { return toStatus; }
    public String getReasonCategory() { return reasonCategory; }
    public String getReasonHash() { return reasonHash; }
    public Integer getAttemptNumber() { return attemptNumber; }
    public AppUser getActor() { return actor; }
    public String getWorkerId() { return workerId; }
    public Instant getOccurredAt() { return occurredAt; }
}
