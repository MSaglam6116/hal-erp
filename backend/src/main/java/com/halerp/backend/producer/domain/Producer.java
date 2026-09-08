package com.halerp.backend.producer.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "producers")
public class Producer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(name = "producer_type", nullable = false, length = 20)
    private ProducerType producerType;

    @Column(nullable = false, length = 200)
    private String name;
    @Column(name = "national_id", length = 11)
    private String nationalId;
    @Column(name = "tax_number", length = 20)
    private String taxNumber;
    @Column(name = "tax_office", length = 100)
    private String taxOffice;
    @Column(length = 30)
    private String phone;
    @Column(length = 150)
    private String email;
    @Column(length = 100)
    private String city;
    @Column(length = 100)
    private String district;
    @Column(length = 500)
    private String address;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT)
    @Column(name = "business_number", nullable = false, length = 100, updatable = false)
    private String businessNumber;
    public String getBusinessNumber() { return businessNumber; }

    protected Producer() {}

    public Producer(Organization organization, ProducerType producerType, String name, String nationalId,
                    String taxNumber, String taxOffice, String phone, String email, String city,
                    String district, String address) {
        this.organization = organization;
        this.producerType = producerType;
        this.name = name;
        this.nationalId = nationalId;
        this.taxNumber = taxNumber;
        this.taxOffice = taxOffice;
        this.phone = phone;
        this.email = email;
        this.city = city;
        this.district = district;
        this.address = address;
        this.active = true;
    }

    @PrePersist
    void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    public void setActive(boolean active) { this.active = active; }
    public void updateDetails(String name, String taxOffice, String phone, String email,
                              String city, String district, String address) {
        this.name = name; this.taxOffice = taxOffice; this.phone = phone; this.email = email;
        this.city = city; this.district = district; this.address = address;
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public ProducerType getProducerType() { return producerType; }
    public String getName() { return name; }
    public String getNationalId() { return nationalId; }
    public String getTaxNumber() { return taxNumber; }
    public String getTaxOffice() { return taxOffice; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getCity() { return city; }
    public String getDistrict() { return district; }
    public String getAddress() { return address; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
