package com.halerp.backend.consignment.domain;

import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "consignment_receipt_items", uniqueConstraints = @UniqueConstraint(
        name = "uk_consignment_receipt_items_product_unit",
        columnNames = {"consignment_receipt_id", "product_id", "unit"}))
public class ConsignmentReceiptItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consignment_receipt_id", nullable = false)
    private ConsignmentReceipt receipt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private UnitOfMeasure unit;
    @Column(name = "unit_weight_kg", precision = 19, scale = 3) private BigDecimal unitWeightKg;
    @Column(name = "gross_weight_kg", precision = 19, scale = 3) private BigDecimal grossWeightKg;
    @Column(name = "tare_weight_kg", precision = 19, scale = 3) private BigDecimal tareWeightKg;
    @Column(name = "net_weight_kg", precision = 19, scale = 3) private BigDecimal netWeightKg;
    @Column(length = 500) private String notes;

    protected ConsignmentReceiptItem() {}
    public ConsignmentReceiptItem(ConsignmentReceipt receipt, Product product, BigDecimal quantity,
                                  UnitOfMeasure unit, BigDecimal unitWeightKg, BigDecimal grossWeightKg,
                                  BigDecimal tareWeightKg, BigDecimal netWeightKg, String notes) {
        this.receipt = receipt;
        this.product = product;
        this.quantity = quantity;
        this.unit = unit;
        this.unitWeightKg = unitWeightKg;
        this.grossWeightKg = grossWeightKg;
        this.tareWeightKg = tareWeightKg;
        this.netWeightKg = netWeightKg;
        this.notes = notes;
    }
    public UUID getId() { return id; }
    public ConsignmentReceipt getReceipt() { return receipt; }
    public Product getProduct() { return product; }
    public BigDecimal getQuantity() { return quantity; }
    public UnitOfMeasure getUnit() { return unit; }
    public BigDecimal getUnitWeightKg() { return unitWeightKg; }
    public BigDecimal getGrossWeightKg() { return grossWeightKg; }
    public BigDecimal getTareWeightKg() { return tareWeightKg; }
    public BigDecimal getNetWeightKg() { return netWeightKg; }
    public String getNotes() { return notes; }
}
