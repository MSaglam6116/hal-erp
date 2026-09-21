package com.halerp.backend.organization.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "branches")
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(length = 100)
    private String district;

    @Column(length = 500)
    private String address;

    @Column(length = 30)
    private String phone;

    @Column(nullable = false)
    private boolean active;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_mode_policy", nullable = false, length = 30)
    private OperatingModePolicy operatingModePolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_business_mode", nullable = false, length = 30)
    private BusinessMode defaultBusinessMode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Branch() {
    }

    public Branch(Company company, String name, String code, String city,
                  String district, String address, String phone) {
        this.company = company;
        this.name = name;
        this.code = code;
        this.city = city;
        this.district = district;
        this.address = address;
        this.phone = phone;
        this.active = true;
        this.operatingModePolicy = OperatingModePolicy.TRADER_ONLY;
        this.defaultBusinessMode = BusinessMode.TRADER;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void setActive(boolean active) { this.active = active; }
    public void configureOperatingMode(OperatingModePolicy policy, BusinessMode defaultMode) {
        if (policy == null || defaultMode == null) {
            throw new IllegalArgumentException("Operating mode policy and default are required");
        }
        if ((policy == OperatingModePolicy.TRADER_ONLY && defaultMode != BusinessMode.TRADER)
                || (policy == OperatingModePolicy.COMMISSION_AGENT_ONLY
                    && defaultMode != BusinessMode.COMMISSION_AGENT)) {
            throw new IllegalArgumentException("Default business mode is inconsistent with branch policy");
        }
        this.operatingModePolicy = policy;
        this.defaultBusinessMode = defaultMode;
    }
    public boolean allows(BusinessMode mode) {
        return operatingModePolicy == OperatingModePolicy.MIXED
                || (operatingModePolicy == OperatingModePolicy.TRADER_ONLY && mode == BusinessMode.TRADER)
                || (operatingModePolicy == OperatingModePolicy.COMMISSION_AGENT_ONLY
                    && mode == BusinessMode.COMMISSION_AGENT);
    }
    public void requireAllowed(BusinessMode mode) {
        if (!allows(mode)) {
            throw new com.halerp.backend.organization.application.OperatingModeViolationException(
                    mode, operatingModePolicy);
        }
    }
    public UUID getId() { return id; }
    public Company getCompany() { return company; }
    public String getName() { return name; }
    public String getCode() { return code; }
    public String getCity() { return city; }
    public String getDistrict() { return district; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public boolean isActive() { return active; }
    public OperatingModePolicy getOperatingModePolicy() { return operatingModePolicy; }
    public BusinessMode getDefaultBusinessMode() { return defaultBusinessMode; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
