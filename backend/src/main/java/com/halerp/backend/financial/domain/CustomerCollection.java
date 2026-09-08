package com.halerp.backend.financial.domain;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.treasury.domain.TreasuryAccount;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "customer_collections")
public class CustomerCollection {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Column(name = "collection_date", nullable = false) private LocalDate collectionDate;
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

    protected CustomerCollection() {}
    public CustomerCollection(Organization organization, Company company, Branch branch, Customer customer,
                              BigDecimal amount, LocalDate date, PaymentMethod method,
                              String referenceNumber, String notes) {
        this(organization, company, branch, customer, amount, date, method, referenceNumber, notes, null);
    }
    public CustomerCollection(Organization organization, Company company, Branch branch, Customer customer,
                              BigDecimal amount, LocalDate date, PaymentMethod method,
                              String referenceNumber, String notes, TreasuryAccount treasuryAccount) {
        this.organization = organization; this.company = company; this.branch = branch; this.customer = customer;
        this.amount = amount; this.collectionDate = date; this.paymentMethod = method;
        this.referenceNumber = referenceNumber; this.notes = notes; this.treasuryAccount = treasuryAccount;
        this.status = FinancialTransactionStatus.COMPLETED;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void cancel() { status = FinancialTransactionStatus.CANCELLED; }
    public UUID getId() { return id; } public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; } public Branch getBranch() { return branch; }
    public Customer getCustomer() { return customer; } public BigDecimal getAmount() { return amount; }
    public LocalDate getCollectionDate() { return collectionDate; } public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public TreasuryAccount getTreasuryAccount() { return treasuryAccount; }
    public String getReferenceNumber() { return referenceNumber; } public String getNotes() { return notes; }
    public FinancialTransactionStatus getStatus() { return status; } public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
