package com.halerp.backend.sale.domain;

import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "sale_items", uniqueConstraints = @UniqueConstraint(
        name = "uk_sale_items_product_unit", columnNames = {"sale_id", "product_id", "unit"}))
public class SaleItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private UnitOfMeasure unit;
    @Column(name = "unit_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;
    @Column(name = "line_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal lineTotal;
    @Column(length = 500)
    private String notes;

    protected SaleItem() {}
    public SaleItem(Sale sale, Product product, BigDecimal quantity, UnitOfMeasure unit,
                    BigDecimal unitPrice, BigDecimal lineTotal, String notes) {
        this.sale = sale;
        this.product = product;
        this.quantity = quantity;
        this.unit = unit;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
        this.notes = notes;
    }
    public UUID getId() { return id; }
    public Sale getSale() { return sale; }
    public Product getProduct() { return product; }
    public BigDecimal getQuantity() { return quantity; }
    public UnitOfMeasure getUnit() { return unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public String getNotes() { return notes; }
}
