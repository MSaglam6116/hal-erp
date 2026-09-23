package com.halerp.backend.settlement.domain;

import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * One attributable consignment sale portion included in a {@link ProducerConsignmentSettlement}:
 * exactly one physical {@code SaleItemLotAllocation} (reused as-is from the existing FIFO physical
 * ledger - never a new parallel allocation mechanism), snapshotted with the unit price and gross
 * proceeds that applied when it was included.
 *
 * <p>{@code active=true} means this line currently counts against the underlying allocation - see
 * {@code uk_producer_settlement_lines_allocation_active}, which guarantees at most one active line
 * per allocation across every settlement, so the same physical sale portion is never paid through
 * two different settlements. A DRAFT settlement's own recalculation deletes and recreates its lines
 * outright (nothing is posted yet); a CONFIRMED settlement's lines become permanently immutable
 * (only {@code active} may later change, exactly once, on reversal) - see V50's
 * {@code protect_producer_settlement_line} trigger.</p>
 */
@Entity
@Table(name = "producer_settlement_lines")
public class ProducerSettlementLine {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "settlement_id", nullable = false, updatable = false)
    private ProducerConsignmentSettlement settlement;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sale_item_lot_allocation_id", nullable = false, updatable = false)
    private SaleItemLotAllocation saleItemLotAllocation;
    @Column(nullable = false, precision = 19, scale = 3, updatable = false) private BigDecimal quantity;
    @Column(name = "unit_price", nullable = false, precision = 19, scale = 4, updatable = false) private BigDecimal unitPrice;
    @Column(name = "gross_proceeds_amount", nullable = false, precision = 19, scale = 2, updatable = false) private BigDecimal grossProceedsAmount;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected ProducerSettlementLine() {}

    public ProducerSettlementLine(ProducerConsignmentSettlement settlement, SaleItemLotAllocation saleItemLotAllocation,
            BigDecimal unitPrice) {
        UUID organizationId = settlement.getOrganization().getId();
        if (!organizationId.equals(saleItemLotAllocation.getSaleItem().getSale().getOrganization().getId())) {
            throw new IllegalArgumentException("Producer settlement line tenant mismatch");
        }
        if (unitPrice == null || unitPrice.signum() < 0) {
            throw new IllegalArgumentException("Unit price cannot be negative");
        }
        this.settlement = settlement;
        this.saleItemLotAllocation = saleItemLotAllocation;
        this.quantity = saleItemLotAllocation.getQuantity();
        this.unitPrice = unitPrice;
        this.grossProceedsAmount = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
        this.active = true;
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }

    /** Idempotent: a no-op if already inactive. Releases the underlying allocation for a future settlement. */
    public void deactivate() { this.active = false; }

    public UUID getId() { return id; }
    public ProducerConsignmentSettlement getSettlement() { return settlement; }
    public SaleItemLotAllocation getSaleItemLotAllocation() { return saleItemLotAllocation; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getGrossProceedsAmount() { return grossProceedsAmount; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
