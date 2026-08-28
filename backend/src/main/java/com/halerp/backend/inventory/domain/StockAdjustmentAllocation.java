package com.halerp.backend.inventory.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "stock_adjustment_allocations", uniqueConstraints = @UniqueConstraint(
        name = "uk_stock_adjustment_allocations_adjustment_lot", columnNames = {"stock_adjustment_id", "lot_id"}))
public class StockAdjustmentAllocation {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "stock_adjustment_id", nullable = false) private StockAdjustment adjustment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "lot_id", nullable = false) private Lot lot;
    @Column(nullable = false, precision = 19, scale = 3) private BigDecimal quantity;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    protected StockAdjustmentAllocation() {}
    public StockAdjustmentAllocation(StockAdjustment adjustment, Lot lot, BigDecimal quantity) {
        this.adjustment = adjustment; this.lot = lot; this.quantity = quantity;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; } public StockAdjustment getAdjustment() { return adjustment; }
    public Lot getLot() { return lot; } public BigDecimal getQuantity() { return quantity; }
    public Instant getCreatedAt() { return createdAt; }
}
