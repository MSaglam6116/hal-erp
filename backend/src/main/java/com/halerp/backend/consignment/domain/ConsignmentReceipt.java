package com.halerp.backend.consignment.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "consignment_receipts", uniqueConstraints = @UniqueConstraint(
        name = "uk_consignment_receipts_org_number", columnNames = {"organization_id", "receipt_number"}))
public class ConsignmentReceipt {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "producer_id", nullable = false)
    private Producer producer;
    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT, writable = true)
    @Column(name = "receipt_number", nullable = false, length = 100, updatable = false)
    private String receiptNumber;
    @Column(name = "receipt_date", nullable = false)
    private LocalDate receiptDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private ConsignmentReceiptStatus status;
    @Column(length = 1000)
    private String notes;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
    private AppUser createdBy;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "completed_by_user_id")
    private AppUser completedBy;
    @Column(name = "completed_at")
    private Instant completedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "reversed_by_user_id")
    private AppUser reversedBy;
    @Column(name = "reversed_at")
    private Instant reversedAt;
    @Column(name = "reversal_reason", length = 500)
    private String reversalReason;
    @Column(name = "inbound_shipment_draft_id", updatable = false)
    private UUID inboundShipmentDraftId;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ConsignmentReceipt() {}

    public ConsignmentReceipt(Organization organization, Company company, Branch branch, Producer producer,
                              LocalDate receiptDate, String notes, AppUser createdBy) {
        this.organization = organization;
        this.company = company;
        this.branch = branch;
        this.producer = producer;
        this.receiptDate = receiptDate;
        this.notes = notes;
        this.createdBy = createdBy;
        this.status = ConsignmentReceiptStatus.DRAFT;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public void updateDraft(Producer producer, LocalDate receiptDate, String notes) {
        requireStatus(ConsignmentReceiptStatus.DRAFT);
        this.producer = producer;
        this.receiptDate = receiptDate;
        this.notes = notes;
    }

    public void complete(AppUser actor, Instant completedAt) {
        requireStatus(ConsignmentReceiptStatus.DRAFT);
        this.completedBy = actor;
        this.completedAt = completedAt;
        this.status = ConsignmentReceiptStatus.COMPLETED;
    }

    public void attachInboundShipmentDraft(UUID draftId) {
        if (status != ConsignmentReceiptStatus.DRAFT || inboundShipmentDraftId != null || draftId == null) {
            throw new IllegalStateException("Inbound source can be attached exactly once while draft");
        }
        inboundShipmentDraftId = draftId;
    }

    public void reverse(AppUser actor, Instant reversedAt, String reason) {
        requireStatus(ConsignmentReceiptStatus.COMPLETED);
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Reversal reason is required");
        this.reversedBy = actor;
        this.reversedAt = reversedAt;
        this.reversalReason = reason.trim();
        this.status = ConsignmentReceiptStatus.REVERSED;
    }

    private void requireStatus(ConsignmentReceiptStatus expected) {
        if (status != expected) throw new IllegalStateException("Consignment receipt must be " + expected);
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Producer getProducer() { return producer; }
    public String getReceiptNumber() { return receiptNumber; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public ConsignmentReceiptStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public AppUser getCreatedBy() { return createdBy; }
    public AppUser getCompletedBy() { return completedBy; }
    public Instant getCompletedAt() { return completedAt; }
    public AppUser getReversedBy() { return reversedBy; }
    public Instant getReversedAt() { return reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public UUID getInboundShipmentDraftId() { return inboundShipmentDraftId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
