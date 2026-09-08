package com.halerp.backend.financial.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.treasury.domain.TreasuryAccount;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "producer_payments")
public class ProducerPayment {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "producer_id", nullable = false)
    private Producer producer;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Column(name = "payment_date", nullable = false) private LocalDate paymentDate;
    @Enumerated(EnumType.STRING) @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "treasury_account_id")
    private TreasuryAccount treasuryAccount;
    @Column(name = "reference_number", length = 100) private String referenceNumber;
    @Column(length = 500) private String notes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private FinancialTransactionStatus status;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT)
    @Column(name = "business_number", nullable = false, length = 100, updatable = false)
    private String businessNumber;
    public String getBusinessNumber() { return businessNumber; }

    protected ProducerPayment() {}
    public ProducerPayment(Organization organization, Company company, Branch branch, Producer producer,
                           BigDecimal amount, LocalDate date, PaymentMethod method,
                           String referenceNumber, String notes) {
        this(organization, company, branch, producer, amount, date, method, referenceNumber, notes, null);
    }
    public ProducerPayment(Organization organization, Company company, Branch branch, Producer producer,
                           BigDecimal amount, LocalDate date, PaymentMethod method,
                           String referenceNumber, String notes, TreasuryAccount treasuryAccount) {
        this.organization = organization; this.company = company; this.branch = branch; this.producer = producer;
        this.amount = amount; this.paymentDate = date; this.paymentMethod = method;
        this.referenceNumber = referenceNumber; this.notes = notes; this.treasuryAccount = treasuryAccount;
        this.status = FinancialTransactionStatus.COMPLETED;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void cancel() { status = FinancialTransactionStatus.CANCELLED; }
    public UUID getId() { return id; } public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; } public Branch getBranch() { return branch; }
    public Producer getProducer() { return producer; } public BigDecimal getAmount() { return amount; }
    public LocalDate getPaymentDate() { return paymentDate; } public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public TreasuryAccount getTreasuryAccount() { return treasuryAccount; }
    public String getReferenceNumber() { return referenceNumber; } public String getNotes() { return notes; }
    public FinancialTransactionStatus getStatus() { return status; } public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
