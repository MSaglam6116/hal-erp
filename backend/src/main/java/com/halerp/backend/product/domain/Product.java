package com.halerp.backend.product.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "products", uniqueConstraints =
        @UniqueConstraint(name = "uk_products_organization_code", columnNames = {"organization_id", "code"}))
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Column(nullable = false, length = 50)
    private String code;
    @Column(nullable = false, length = 150)
    private String name;
    @Column(length = 100)
    private String category;
    @Enumerated(EnumType.STRING)
    @Column(name = "default_unit", nullable = false, length = 20)
    private UnitOfMeasure defaultUnit;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Product() {}
    public Product(Organization organization, String code, String name, String category, UnitOfMeasure defaultUnit) {
        this.organization = organization;
        this.code = code;
        this.name = name;
        this.category = category;
        this.defaultUnit = defaultUnit;
        this.active = true;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void setActive(boolean active) { this.active = active; }
    public void updateDetails(String name, String category, UnitOfMeasure defaultUnit) {
        this.name = name; this.category = category; this.defaultUnit = defaultUnit;
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public UnitOfMeasure getDefaultUnit() { return defaultUnit; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
