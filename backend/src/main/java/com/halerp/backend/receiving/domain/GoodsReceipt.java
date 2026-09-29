package com.halerp.backend.receiving.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.producer.domain.Producer;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "goods_receipts", uniqueConstraints =
        @UniqueConstraint(name = "uk_goods_receipts_branch_number", columnNames = {"branch_id", "receipt_number"}))
public class GoodsReceipt {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producer_id", nullable = false)
    private Producer producer;
    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT, writable = true)
    @Column(name = "receipt_number", nullable = false, length = 100, updatable = false)
    private String receiptNumber;
    @Column(name = "receipt_date", nullable = false)
    private LocalDate receiptDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GoodsReceiptStatus status;
    @Column(length = 1000)
    private String notes;
    @Column(name = "purchase_subtotal", precision = 19, scale = 2)
    private BigDecimal purchaseSubtotal;
    @Column(name = "charge_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal chargeTotal;
    @Column(name = "producer_payable_amount", precision = 19, scale = 2)
    private BigDecimal producerPayableAmount;
    @Column(name = "inbound_shipment_draft_id", updatable = false)
    private UUID inboundShipmentDraftId;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected GoodsReceipt() {}
    public GoodsReceipt(Organization organization, Company company, Branch branch, Producer producer,
                        String receiptNumber, LocalDate receiptDate, String notes) {
        this.organization = organization;
        this.company = company;
        this.branch = branch;
        this.producer = producer;
        this.receiptNumber = receiptNumber;
        this.receiptDate = receiptDate;
        this.notes = notes;
        this.chargeTotal = new BigDecimal("0.00");
        this.status = GoodsReceiptStatus.DRAFT;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void complete(BigDecimal purchaseSubtotal, BigDecimal chargeTotal, BigDecimal producerPayableAmount) {
        this.purchaseSubtotal = purchaseSubtotal;
        this.chargeTotal = chargeTotal;
        this.producerPayableAmount = producerPayableAmount;
        status = GoodsReceiptStatus.COMPLETED;
    }
    public void updateDraft(Producer producer, LocalDate receiptDate, String notes) {
        if (status != GoodsReceiptStatus.DRAFT) throw new IllegalStateException("Only DRAFT receipts can be updated");
        this.producer = producer;
        this.receiptDate = receiptDate;
        this.notes = notes;
        this.purchaseSubtotal = null;
        this.chargeTotal = new BigDecimal("0.00");
        this.producerPayableAmount = null;
    }
    public void attachInboundShipmentDraft(UUID draftId) {
        if (status != GoodsReceiptStatus.DRAFT || inboundShipmentDraftId != null || draftId == null) {
            throw new IllegalStateException("Inbound source can be attached exactly once while draft");
        }
        inboundShipmentDraftId = draftId;
    }
    public void cancel() {
        if (status != GoodsReceiptStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT receipts can be cancelled");
        }
        status = GoodsReceiptStatus.CANCELLED;
    }
    public void reverse() {
        if (status != GoodsReceiptStatus.COMPLETED) {
            throw new IllegalStateException("Only COMPLETED receipts can be reversed");
        }
        status = GoodsReceiptStatus.REVERSED;
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Producer getProducer() { return producer; }
    public String getReceiptNumber() { return receiptNumber; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public GoodsReceiptStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public BigDecimal getPurchaseSubtotal() { return purchaseSubtotal; }
    public BigDecimal getChargeTotal() { return chargeTotal; }
    public BigDecimal getProducerPayableAmount() { return producerPayableAmount; }
    public UUID getInboundShipmentDraftId() { return inboundShipmentDraftId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
