package com.halerp.backend.sale.domain;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.organization.domain.*;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "sales", uniqueConstraints =
        @UniqueConstraint(name = "uk_sales_branch_number", columnNames = {"branch_id", "sale_number"}))
public class Sale {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;
    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT, writable = true)
    @Column(name = "sale_number", nullable = false, length = 100, updatable = false)
    private String saleNumber;
    @Column(name = "sale_date", nullable = false)
    private LocalDate saleDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private SaleStatus status;
    @Column(length = 1000)
    private String notes;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;
    @Column(name = "charge_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal chargeTotal;
    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Sale() {}
    public Sale(Organization organization, Company company, Branch branch, Customer customer,
                String saleNumber, LocalDate saleDate, String notes, BigDecimal subtotal, BigDecimal totalAmount) {
        this.organization = organization;
        this.company = company;
        this.branch = branch;
        this.customer = customer;
        this.saleNumber = saleNumber;
        this.saleDate = saleDate;
        this.notes = notes;
        this.subtotal = subtotal;
        this.chargeTotal = new BigDecimal("0.00");
        this.totalAmount = totalAmount;
        this.status = SaleStatus.DRAFT;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void complete(BigDecimal chargeTotal, BigDecimal totalAmount) {
        this.chargeTotal = chargeTotal;
        this.totalAmount = totalAmount;
        status = SaleStatus.COMPLETED;
    }
    public void updateDraft(Customer customer, LocalDate saleDate, String notes,
                            BigDecimal subtotal) {
        if (status != SaleStatus.DRAFT) throw new IllegalStateException("Only DRAFT sales can be updated");
        this.customer = customer;
        this.saleDate = saleDate;
        this.notes = notes;
        this.subtotal = subtotal;
        this.chargeTotal = new BigDecimal("0.00");
        this.totalAmount = subtotal;
    }
    public void cancel() { status = SaleStatus.CANCELLED; }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Customer getCustomer() { return customer; }
    public String getSaleNumber() { return saleNumber; }
    public LocalDate getSaleDate() { return saleDate; }
    public SaleStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getChargeTotal() { return chargeTotal; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
