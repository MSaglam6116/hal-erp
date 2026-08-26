package com.halerp.backend.sale.domain;

import com.halerp.backend.inventory.domain.Lot;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sale_item_lot_allocations", uniqueConstraints = @UniqueConstraint(
        name = "uk_sale_allocations_item_lot", columnNames = {"sale_item_id", "lot_id"}))
public class SaleItemLotAllocation {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sale_item_id", nullable = false)
    private SaleItem saleItem;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "lot_id", nullable = false)
    private Lot lot;
    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SaleItemLotAllocation() {}
    public SaleItemLotAllocation(SaleItem saleItem, Lot lot, BigDecimal quantity) {
        this.saleItem = saleItem;
        this.lot = lot;
        this.quantity = quantity;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public SaleItem getSaleItem() { return saleItem; }
    public Lot getLot() { return lot; }
    public BigDecimal getQuantity() { return quantity; }
    public Instant getCreatedAt() { return createdAt; }
}
