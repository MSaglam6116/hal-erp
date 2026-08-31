package com.halerp.backend.onboarding.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "opening_inventory_records", uniqueConstraints = @UniqueConstraint(
        name = "uk_opening_inventory_import_row", columnNames = "import_row_id"))
public class OpeningInventoryRecord {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "import_row_id") private ImportRow importRow;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id") private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id") private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id") private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id") private Product product;
    @Column(nullable = false, precision = 19, scale = 3) private BigDecimal quantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private UnitOfMeasure unit;
    @Column(name = "unit_cost", precision = 19, scale = 4) private BigDecimal unitCost;
    @Column(name = "adoption_date", nullable = false) private LocalDate adoptionDate;
    @Column(nullable = false, length = 500) private String reason;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private OpeningInventoryStatus status;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_user_id") private AppUser createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "reversed_at") private Instant reversedAt;

    protected OpeningInventoryRecord() {}
    public OpeningInventoryRecord(ImportRow row, Organization organization, Branch branch, Product product,
                                  BigDecimal quantity, UnitOfMeasure unit, BigDecimal unitCost,
                                  LocalDate adoptionDate, String reason, AppUser actor) {
        this.importRow = row; this.organization = organization; this.company = branch.getCompany(); this.branch = branch;
        this.product = product; this.quantity = quantity; this.unit = unit; this.unitCost = unitCost;
        this.adoptionDate = adoptionDate; this.reason = reason; this.createdBy = actor;
        this.status = OpeningInventoryStatus.ACTIVE;
    }
    @PrePersist void createTime() { createdAt = Instant.now(); }
    public void reverse() { if (status != OpeningInventoryStatus.ACTIVE) throw new IllegalStateException("Opening inventory already reversed"); status = OpeningInventoryStatus.REVERSED; reversedAt = Instant.now(); }
    public UUID getId() { return id; }
    public ImportRow getImportRow() { return importRow; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Product getProduct() { return product; }
    public BigDecimal getQuantity() { return quantity; }
    public UnitOfMeasure getUnit() { return unit; }
    public BigDecimal getUnitCost() { return unitCost; }
    public LocalDate getAdoptionDate() { return adoptionDate; }
    public String getReason() { return reason; }
    public OpeningInventoryStatus getStatus() { return status; }
    public AppUser getCreatedBy() { return createdBy; }
}
