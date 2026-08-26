package com.halerp.backend.receiving.domain;

import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "goods_receipt_items")
public class GoodsReceiptItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goods_receipt_id", nullable = false)
    private GoodsReceipt goodsReceipt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UnitOfMeasure unit;
    @Column(name = "unit_weight_kg", precision = 19, scale = 3)
    private BigDecimal unitWeightKg;
    @Column(name = "gross_weight_kg", precision = 19, scale = 3)
    private BigDecimal grossWeightKg;
    @Column(name = "tare_weight_kg", precision = 19, scale = 3)
    private BigDecimal tareWeightKg;
    @Column(name = "net_weight_kg", precision = 19, scale = 3)
    private BigDecimal netWeightKg;
    @Column(name = "unit_cost", precision = 19, scale = 4)
    private BigDecimal unitCost;
    @Column(length = 500)
    private String notes;

    protected GoodsReceiptItem() {}
    public GoodsReceiptItem(GoodsReceipt goodsReceipt, Product product, BigDecimal quantity, UnitOfMeasure unit,
                            BigDecimal unitWeightKg, BigDecimal grossWeightKg, BigDecimal tareWeightKg,
                            BigDecimal netWeightKg, BigDecimal unitCost, String notes) {
        this.goodsReceipt = goodsReceipt;
        this.product = product;
        this.quantity = quantity;
        this.unit = unit;
        this.unitWeightKg = unitWeightKg;
        this.grossWeightKg = grossWeightKg;
        this.tareWeightKg = tareWeightKg;
        this.netWeightKg = netWeightKg;
        this.unitCost = unitCost;
        this.notes = notes;
    }
    public UUID getId() { return id; }
    public GoodsReceipt getGoodsReceipt() { return goodsReceipt; }
    public Product getProduct() { return product; }
    public BigDecimal getQuantity() { return quantity; }
    public UnitOfMeasure getUnit() { return unit; }
    public BigDecimal getUnitWeightKg() { return unitWeightKg; }
    public BigDecimal getGrossWeightKg() { return grossWeightKg; }
    public BigDecimal getTareWeightKg() { return tareWeightKg; }
    public BigDecimal getNetWeightKg() { return netWeightKg; }
    public BigDecimal getUnitCost() { return unitCost; }
    public String getNotes() { return notes; }
}
