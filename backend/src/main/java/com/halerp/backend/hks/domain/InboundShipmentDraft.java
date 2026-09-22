package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inbound_shipment_drafts")
public class InboundShipmentDraft {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false) private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false) private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "workplace_mapping_id") private HksWorkplaceMapping workplaceMapping;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producer_id") private Producer producer;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40) private InboundShipmentStatus status;
    @Column(name = "grouping_key", nullable = false, length = 900) private String groupingKey;
    @Column(name = "vehicle_plate", length = 100) private String vehiclePlate;
    @Column(name = "document_number", length = 250) private String documentNumber;
    @Column(name = "notification_date_raw", length = 100) private String notificationDateRaw;
    @Column(name = "sender_summary", length = 500) private String senderSummary;
    @Enumerated(EnumType.STRING) @Column(name = "party_resolution_status", nullable = false, length = 30) private InboundResolutionStatus partyResolutionStatus;
    @Enumerated(EnumType.STRING) @Column(name = "workplace_resolution_status", nullable = false, length = 30) private InboundResolutionStatus workplaceResolutionStatus;
    @Column(name = "ambiguous_grouping", nullable = false) private boolean ambiguousGrouping;
    @Column(name = "remote_changed_after_verification", nullable = false) private boolean remoteChangedAfterVerification;
    @Enumerated(EnumType.STRING) @Column(name = "converted_receipt_type", length = 30) private InboundReceiptType convertedReceiptType;
    @Column(name = "converted_goods_receipt_id") private UUID convertedGoodsReceiptId;
    @Column(name = "converted_consignment_receipt_id") private UUID convertedConsignmentReceiptId;
    @Column(name = "converted_at") private Instant convertedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "converted_by_user_id") private AppUser convertedBy;
    @Column(name = "verified_at") private Instant verifiedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "verified_by_user_id") private AppUser verifiedBy;
    @Column(name = "cancelled_at") private Instant cancelledAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "cancelled_by_user_id") private AppUser cancelledBy;
    @Column(name = "cancellation_reason", length = 500) private String cancellationReason;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false) private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected InboundShipmentDraft() {}

    public InboundShipmentDraft(Organization organization, HksAccount account, Branch branch, String groupingKey,
            String vehiclePlate, String documentNumber, String notificationDateRaw, String senderSummary,
            boolean ambiguousGrouping, AppUser createdBy) {
        if (!organization.getId().equals(account.getOrganization().getId())
                || !organization.getId().equals(branch.getCompany().getOrganization().getId())) {
            throw new IllegalArgumentException("Inbound draft tenant mismatch");
        }
        this.organization = organization;
        this.account = account;
        this.branch = branch;
        this.groupingKey = required(groupingKey);
        this.vehiclePlate = clean(vehiclePlate);
        this.documentNumber = clean(documentNumber);
        this.notificationDateRaw = clean(notificationDateRaw);
        this.senderSummary = clean(senderSummary);
        this.ambiguousGrouping = ambiguousGrouping;
        this.partyResolutionStatus = InboundResolutionStatus.UNMATCHED;
        this.workplaceResolutionStatus = InboundResolutionStatus.UNMATCHED;
        this.status = ambiguousGrouping ? InboundShipmentStatus.REQUIRES_REVIEW : InboundShipmentStatus.DRAFT;
        this.createdBy = createdBy;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void resolveParty(Producer producer, InboundResolutionStatus resolution) {
        requireEditable();
        this.producer = producer;
        this.partyResolutionStatus = resolution;
    }
    public void resolveWorkplace(HksWorkplaceMapping mapping, InboundResolutionStatus resolution) {
        requireEditable();
        this.workplaceMapping = mapping;
        this.workplaceResolutionStatus = resolution;
    }
    public void setWorkflowStatus(InboundShipmentStatus status) {
        requireEditable();
        if (status == InboundShipmentStatus.CONVERTED || status == InboundShipmentStatus.CANCELLED) {
            throw new IllegalArgumentException("Terminal inbound status must use its explicit transition");
        }
        this.status = status;
    }
    public void markVerified(AppUser actor, Instant now) {
        requireEditable();
        this.verifiedBy = actor;
        this.verifiedAt = now;
        this.remoteChangedAfterVerification = false;
        this.status = InboundShipmentStatus.VERIFIED;
    }
    public void markRemoteChanged() {
        this.remoteChangedAfterVerification = true;
        if (status != InboundShipmentStatus.CONVERTED && status != InboundShipmentStatus.CANCELLED) {
            this.status = InboundShipmentStatus.REQUIRES_REVIEW;
        }
    }
    public void acknowledgeRemoteChange() {
        requireEditable();
        if (!remoteChangedAfterVerification) throw new IllegalStateException("No remote change awaits review");
        remoteChangedAfterVerification = false;
        status = InboundShipmentStatus.REQUIRES_REVIEW;
    }
    public void convert(InboundReceiptType type, UUID receiptId, AppUser actor, Instant now) {
        if (status != InboundShipmentStatus.VERIFIED || remoteChangedAfterVerification) {
            throw new IllegalStateException("Only a stable VERIFIED inbound draft can be converted");
        }
        convertedReceiptType = type;
        if (type == InboundReceiptType.PURCHASE) convertedGoodsReceiptId = receiptId;
        else convertedConsignmentReceiptId = receiptId;
        convertedBy = actor;
        convertedAt = now;
        status = InboundShipmentStatus.CONVERTED;
    }
    public void cancel(AppUser actor, Instant now, String reason) {
        requireEditable();
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Cancellation reason is required");
        cancelledBy = actor;
        cancelledAt = now;
        cancellationReason = reason.trim();
        status = InboundShipmentStatus.CANCELLED;
    }
    private void requireEditable() {
        if (status == InboundShipmentStatus.CONVERTED || status == InboundShipmentStatus.CANCELLED) {
            throw new IllegalStateException("Inbound draft is no longer editable");
        }
    }
    private static String required(String value) { if (value == null || value.isBlank()) throw new IllegalArgumentException("Grouping key is required"); return value; }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public Branch getBranch() { return branch; }
    public HksWorkplaceMapping getWorkplaceMapping() { return workplaceMapping; }
    public Producer getProducer() { return producer; }
    public InboundShipmentStatus getStatus() { return status; }
    public String getGroupingKey() { return groupingKey; }
    public String getVehiclePlate() { return vehiclePlate; }
    public String getDocumentNumber() { return documentNumber; }
    public String getNotificationDateRaw() { return notificationDateRaw; }
    public String getSenderSummary() { return senderSummary; }
    public InboundResolutionStatus getPartyResolutionStatus() { return partyResolutionStatus; }
    public InboundResolutionStatus getWorkplaceResolutionStatus() { return workplaceResolutionStatus; }
    public boolean isAmbiguousGrouping() { return ambiguousGrouping; }
    public boolean isRemoteChangedAfterVerification() { return remoteChangedAfterVerification; }
    public InboundReceiptType getConvertedReceiptType() { return convertedReceiptType; }
    public UUID getConvertedGoodsReceiptId() { return convertedGoodsReceiptId; }
    public UUID getConvertedConsignmentReceiptId() { return convertedConsignmentReceiptId; }
    public Instant getConvertedAt() { return convertedAt; }
    public AppUser getConvertedBy() { return convertedBy; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public AppUser getVerifiedBy() { return verifiedBy; }
    public Instant getCancelledAt() { return cancelledAt; }
    public AppUser getCancelledBy() { return cancelledBy; }
    public String getCancellationReason() { return cancellationReason; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
