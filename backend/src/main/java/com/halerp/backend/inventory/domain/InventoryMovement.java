package com.halerp.backend.inventory.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_movements", uniqueConstraints = @UniqueConstraint(
        name = "uk_inventory_movements_reference",
        columnNames = {"reference_type", "reference_id", "movement_type"}))
public class InventoryMovement {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "lot_id")
    private Lot lot;
    @Enumerated(EnumType.STRING) @Column(name = "movement_type", nullable = false, length = 30)
    private InventoryMovementType movementType;
    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private UnitOfMeasure unit;
    @Column(name = "reference_type", nullable = false, length = 50)
    private String referenceType;
    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InventoryMovement() {}
    public InventoryMovement(Lot lot, InventoryMovementType movementType, BigDecimal quantity,
                             String referenceType, UUID referenceId, Instant occurredAt) {
        validateQuantitySign(movementType, quantity);
        this.organization = lot.getOrganization();
        this.company = lot.getCompany();
        this.branch = lot.getBranch();
        this.product = lot.getProduct();
        this.lot = lot;
        this.movementType = movementType;
        this.quantity = quantity;
        this.unit = lot.getUnit();
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.occurredAt = occurredAt;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Branch getBranch() { return branch; }
    public Product getProduct() { return product; }
    public Lot getLot() { return lot; }
    public InventoryMovementType getMovementType() { return movementType; }
    public BigDecimal getQuantity() { return quantity; }
    public String getReferenceType() { return referenceType; }
    public UUID getReferenceId() { return referenceId; }
    public UnitOfMeasure getUnit() { return unit; }
    public Instant getOccurredAt() { return occurredAt; }
    public Instant getCreatedAt() { return createdAt; }

    private static void validateQuantitySign(InventoryMovementType type, BigDecimal quantity) {
        boolean incoming = type == InventoryMovementType.GOODS_RECEIPT
                || type == InventoryMovementType.CONSIGNMENT_RECEIPT
                || type == InventoryMovementType.OPENING_INVENTORY
                || type == InventoryMovementType.SALE_RETURN
                || type == InventoryMovementType.ADJUSTMENT_IN
                || type == InventoryMovementType.ADJUSTMENT_OUT_REVERSAL
                || type == InventoryMovementType.WASTE_REVERSAL
                || type == InventoryMovementType.STOCK_TRANSFER_IN
                || type == InventoryMovementType.STOCK_TRANSFER_OUT_REVERSAL
                || type == InventoryMovementType.TRANSFER_IN;
        if ((incoming && quantity.signum() <= 0) || (!incoming && quantity.signum() >= 0)) {
            throw new IllegalArgumentException("Inventory movement quantity sign does not match movement type");
        }
    }
}
