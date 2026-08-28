package com.halerp.backend.commercial.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "commercial_charge_definitions", uniqueConstraints = @UniqueConstraint(
        name = "uk_charge_definitions_organization_code", columnNames = {"organization_id", "code"}))
public class CommercialChargeDefinition {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Column(nullable = false, length = 50) private String code;
    @Column(nullable = false, length = 150) private String name;
    @Enumerated(EnumType.STRING) @Column(name = "charge_type", nullable = false, length = 30)
    private CommercialChargeType chargeType;
    @Enumerated(EnumType.STRING) @Column(name = "calculation_type", nullable = false, length = 20)
    private CommercialCalculationType calculationType;
    @Column(precision = 9, scale = 4) private BigDecimal rate;
    @Column(name = "fixed_amount", precision = 19, scale = 2) private BigDecimal fixedAmount;
    @Enumerated(EnumType.STRING) @Column(name = "transaction_type", length = 30)
    private CommercialTransactionType transactionType;
    @Enumerated(EnumType.STRING) @Column(length = 10)
    private CommercialEffect effect;
    @Enumerated(EnumType.STRING) @Column(name = "base_type", length = 30)
    private CommercialBaseType baseType;
    @Column(name = "auto_apply") private Boolean autoApply;
    @Column(name = "effective_from") private LocalDate effectiveFrom;
    @Column(name = "effective_to") private LocalDate effectiveTo;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected CommercialChargeDefinition() {}
    public CommercialChargeDefinition(Organization organization, String code, String name,
            CommercialChargeType chargeType, CommercialCalculationType calculationType,
            BigDecimal rate, BigDecimal fixedAmount, CommercialTransactionType transactionType,
            CommercialEffect effect, CommercialBaseType baseType, boolean autoApply,
            LocalDate effectiveFrom, LocalDate effectiveTo) {
        this.organization = organization; this.code = code; this.name = name;
        this.chargeType = chargeType; this.calculationType = calculationType;
        this.rate = rate; this.fixedAmount = fixedAmount; this.active = true;
        this.transactionType = transactionType; this.effect = effect; this.baseType = baseType;
        this.autoApply = autoApply; this.effectiveFrom = effectiveFrom; this.effectiveTo = effectiveTo;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void setActive(boolean active) { this.active = active; }
    public void expireOn(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public UUID getId() { return id; } public Organization getOrganization() { return organization; }
    public String getCode() { return code; } public String getName() { return name; }
    public CommercialChargeType getChargeType() { return chargeType; }
    public CommercialCalculationType getCalculationType() { return calculationType; }
    /** Percentage points: 5.0000 means five percent, not 0.05. */
    public BigDecimal getRate() { return rate; }
    public BigDecimal getFixedAmount() { return fixedAmount; } public boolean isActive() { return active; }
    public CommercialTransactionType getTransactionType() { return transactionType; }
    public CommercialEffect getEffect() { return effect; }
    public CommercialBaseType getBaseType() { return baseType; }
    public Boolean getAutoApply() { return autoApply; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public Instant getCreatedAt() { return createdAt; } public Instant getUpdatedAt() { return updatedAt; }
}
