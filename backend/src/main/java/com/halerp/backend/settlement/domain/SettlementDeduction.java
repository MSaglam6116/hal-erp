package com.halerp.backend.settlement.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One itemized, operator-documented deduction from a {@link ProducerConsignmentSettlement}'s gross
 * proceeds, separate from the settlement's own dedicated commission fields. Never auto-populated
 * from a Phase 5E {@code HksRusumAssessment} - see {@link SettlementDeductionCategory}. Addable and
 * removable only while the settlement is DRAFT; permanent once the settlement is CONFIRMED.
 */
@Entity
@Table(name = "producer_settlement_deductions")
public class SettlementDeduction {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "settlement_id", nullable = false, updatable = false)
    private ProducerConsignmentSettlement settlement;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30, updatable = false) private SettlementDeductionCategory category;
    @Column(nullable = false, length = 500, updatable = false) private String description;
    @Column(nullable = false, precision = 19, scale = 2, updatable = false) private BigDecimal amount;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected SettlementDeduction() {}

    public SettlementDeduction(ProducerConsignmentSettlement settlement, SettlementDeductionCategory category,
            String description, BigDecimal amount) {
        if (category == null) throw new IllegalArgumentException("Deduction category is required");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("Deduction description is required");
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("Deduction amount must be positive");
        this.settlement = settlement;
        this.category = category;
        this.description = description.trim();
        this.amount = amount;
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public ProducerConsignmentSettlement getSettlement() { return settlement; }
    public SettlementDeductionCategory getCategory() { return category; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
