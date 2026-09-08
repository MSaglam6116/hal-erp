package com.halerp.backend.inventory.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_adjustments")
public class StockAdjustment {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false) private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false) private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false) private Product product;
    @Enumerated(EnumType.STRING) @Column(name = "adjustment_type", nullable = false, length = 30) private StockAdjustmentType type;
    @Column(nullable = false, precision = 19, scale = 3) private BigDecimal quantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private UnitOfMeasure unit;
    @Column(nullable = false, length = 500) private String reason;
    @Column(length = 1000) private String notes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private StockAdjustmentStatus status;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id", nullable = false) private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT)
    @Column(name = "business_number", nullable = false, length = 100, updatable = false)
    private String businessNumber;
    public String getBusinessNumber() { return businessNumber; }

    protected StockAdjustment() {}
    public StockAdjustment(Organization organization, Company company, Branch branch, Product product,
                           StockAdjustmentType type, BigDecimal quantity, UnitOfMeasure unit,
                           String reason, String notes, AppUser createdBy) {
        this.organization = organization; this.company = company; this.branch = branch; this.product = product;
        this.type = type; this.quantity = quantity; this.unit = unit; this.reason = reason;
        this.notes = notes; this.createdBy = createdBy; this.status = StockAdjustmentStatus.ACTIVE;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; } public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; } public Branch getBranch() { return branch; }
    public Product getProduct() { return product; } public StockAdjustmentType getType() { return type; }
    public BigDecimal getQuantity() { return quantity; } public UnitOfMeasure getUnit() { return unit; }
    public String getReason() { return reason; } public String getNotes() { return notes; }
    public StockAdjustmentStatus getStatus() { return status; }
    public void reverse() {
        if (status != StockAdjustmentStatus.ACTIVE) {
            throw new IllegalStateException("Stock adjustment is not active");
        }
        status = StockAdjustmentStatus.REVERSED;
    }
    public AppUser getCreatedBy() { return createdBy; } public Instant getCreatedAt() { return createdAt; }
}
