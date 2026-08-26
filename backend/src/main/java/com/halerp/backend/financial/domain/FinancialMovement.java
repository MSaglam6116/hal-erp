package com.halerp.backend.financial.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "financial_movements", uniqueConstraints = {
        @UniqueConstraint(name = "uk_financial_movements_source",
                columnNames = {"reference_type", "reference_id", "movement_type"}),
        @UniqueConstraint(name = "uk_financial_movements_reversal", columnNames = "reversal_of_movement_id")
})
public class FinancialMovement {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "financial_account_id", nullable = false)
    private FinancialAccount financialAccount;
    @Enumerated(EnumType.STRING) @Column(name = "movement_type", nullable = false, length = 40)
    private FinancialMovementType movementType;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(name = "movement_date", nullable = false)
    private LocalDate movementDate;
    @Column(name = "reference_type", nullable = false, length = 50)
    private String referenceType;
    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;
    @Column(length = 500)
    private String description;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reversal_of_movement_id")
    private FinancialMovement reversalOfMovement;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FinancialMovement() {}
    public FinancialMovement(FinancialAccount account, FinancialMovementType type, BigDecimal amount,
                             LocalDate movementDate, String referenceType, UUID referenceId,
                             String description, FinancialMovement reversalOfMovement) {
        this.organization = account.getOrganization();
        this.financialAccount = account;
        this.movementType = type;
        this.amount = amount;
        this.movementDate = movementDate;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.description = description;
        this.reversalOfMovement = reversalOfMovement;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public FinancialAccount getFinancialAccount() { return financialAccount; }
    public FinancialMovementType getMovementType() { return movementType; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getMovementDate() { return movementDate; }
    public String getReferenceType() { return referenceType; }
    public UUID getReferenceId() { return referenceId; }
    public String getDescription() { return description; }
    public FinancialMovement getReversalOfMovement() { return reversalOfMovement; }
    public Instant getCreatedAt() { return createdAt; }
}
