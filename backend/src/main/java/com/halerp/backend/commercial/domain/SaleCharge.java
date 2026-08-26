package com.halerp.backend.commercial.domain;

import com.halerp.backend.commercial.application.CommercialChargeCalculation;
import com.halerp.backend.commercial.application.CommercialChargeTenantBoundaryException;
import com.halerp.backend.sale.domain.Sale;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@org.hibernate.annotations.Immutable
@Table(name = "sale_charges", uniqueConstraints =
        @UniqueConstraint(name = "uk_sale_charges_definition", columnNames = {"sale_id", "charge_definition_id"}))
public class SaleCharge {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "charge_definition_id")
    private CommercialChargeDefinition chargeDefinition;
    @Column(name = "charge_code", nullable = false, length = 50)
    private String chargeCode;
    @Column(name = "charge_name", nullable = false, length = 150)
    private String chargeName;
    @Enumerated(EnumType.STRING) @Column(name = "charge_type", nullable = false, length = 30)
    private CommercialChargeType chargeType;
    @Enumerated(EnumType.STRING) @Column(name = "calculation_type", nullable = false, length = 20)
    private CommercialCalculationType calculationType;
    @Column(precision = 9, scale = 4)
    private BigDecimal rate;
    @Column(name = "fixed_amount", precision = 19, scale = 2)
    private BigDecimal fixedAmount;
    @Column(name = "base_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal baseAmount;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SaleCharge() {}

    public SaleCharge(Sale sale, CommercialChargeDefinition definition,
                      CommercialChargeCalculation calculation) {
        if (!sale.getOrganization().getId().equals(definition.getOrganization().getId())) {
            throw new CommercialChargeTenantBoundaryException();
        }
        this.sale = sale;
        this.chargeDefinition = definition;
        this.chargeCode = definition.getCode();
        this.chargeName = definition.getName();
        this.chargeType = definition.getChargeType();
        this.calculationType = definition.getCalculationType();
        this.rate = calculation.rate();
        this.fixedAmount = calculation.fixedAmount();
        this.baseAmount = calculation.baseAmount();
        this.amount = calculation.amount();
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public Sale getSale() { return sale; }
    public CommercialChargeDefinition getChargeDefinition() { return chargeDefinition; }
    public String getChargeCode() { return chargeCode; }
    public String getChargeName() { return chargeName; }
    public CommercialChargeType getChargeType() { return chargeType; }
    public CommercialCalculationType getCalculationType() { return calculationType; }
    public BigDecimal getRate() { return rate; }
    public BigDecimal getFixedAmount() { return fixedAmount; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public BigDecimal getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
