package com.halerp.backend.commercial.domain;

import com.halerp.backend.commercial.application.CommercialChargeCalculation;
import com.halerp.backend.commercial.application.CommercialChargeTenantBoundaryException;
import com.halerp.backend.commercial.application.InvalidCommercialChargeConfigurationException;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@org.hibernate.annotations.Immutable
@Table(name = "goods_receipt_charges", uniqueConstraints = @UniqueConstraint(
        name = "uk_receipt_charges_definition",
        columnNames = {"goods_receipt_id", "charge_definition_id"}))
public class GoodsReceiptCharge {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "goods_receipt_id", nullable = false)
    private GoodsReceipt goodsReceipt;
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
    @Enumerated(EnumType.STRING) @Column(name = "transaction_type", length = 30)
    private CommercialTransactionType transactionType;
    @Enumerated(EnumType.STRING) @Column(length = 10)
    private CommercialEffect effect;
    @Enumerated(EnumType.STRING) @Column(name = "base_type", length = 30)
    private CommercialBaseType baseType;
    @Column(precision = 9, scale = 4)
    private BigDecimal rate;
    @Column(name = "fixed_amount", precision = 19, scale = 2)
    private BigDecimal fixedAmount;
    @Column(name = "base_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal baseAmount;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(name = "signed_amount", precision = 19, scale = 2)
    private BigDecimal signedAmount;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected GoodsReceiptCharge() {}

    public GoodsReceiptCharge(GoodsReceipt goodsReceipt, CommercialChargeDefinition definition,
                              CommercialChargeCalculation calculation) {
        if (!goodsReceipt.getOrganization().getId().equals(definition.getOrganization().getId())) {
            throw new CommercialChargeTenantBoundaryException();
        }
        if (definition.getTransactionType() != CommercialTransactionType.GOODS_RECEIPT
                || definition.getBaseType() != CommercialBaseType.PURCHASE_SUBTOTAL) {
            throw new InvalidCommercialChargeConfigurationException(
                    "Commercial definition is not applicable to a goods receipt");
        }
        this.goodsReceipt = goodsReceipt;
        this.chargeDefinition = definition;
        this.chargeCode = definition.getCode();
        this.chargeName = definition.getName();
        this.chargeType = definition.getChargeType();
        this.calculationType = definition.getCalculationType();
        this.transactionType = definition.getTransactionType();
        this.effect = definition.getEffect();
        this.baseType = definition.getBaseType();
        this.rate = calculation.rate();
        this.fixedAmount = calculation.fixedAmount();
        this.baseAmount = calculation.baseAmount();
        this.amount = calculation.amount();
        this.signedAmount = calculation.signedAmount();
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public GoodsReceipt getGoodsReceipt() { return goodsReceipt; }
    public CommercialChargeDefinition getChargeDefinition() { return chargeDefinition; }
    public String getChargeCode() { return chargeCode; }
    public String getChargeName() { return chargeName; }
    public CommercialChargeType getChargeType() { return chargeType; }
    public CommercialCalculationType getCalculationType() { return calculationType; }
    public CommercialTransactionType getTransactionType() { return transactionType; }
    public CommercialEffect getEffect() { return effect; }
    public CommercialBaseType getBaseType() { return baseType; }
    public BigDecimal getRate() { return rate; }
    public BigDecimal getFixedAmount() { return fixedAmount; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getSignedAmount() { return signedAmount; }
    public Instant getCreatedAt() { return createdAt; }
}
