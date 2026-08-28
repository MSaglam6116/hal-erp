package com.halerp.backend.inventory.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.receiving.domain.GoodsReceiptItem;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_lots_lot_number", columnNames = "lot_number"),
        @UniqueConstraint(name = "uk_lots_goods_receipt_item", columnNames = "goods_receipt_item_id")
})
public class Lot {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "producer_id", nullable = false)
    private Producer producer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "goods_receipt_id", nullable = false)
    private GoodsReceipt goodsReceipt;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "goods_receipt_item_id", nullable = false)
    private GoodsReceiptItem goodsReceiptItem;
    @Column(name = "lot_number", nullable = false, length = 100)
    private String lotNumber;
    @Column(name = "received_quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal receivedQuantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private UnitOfMeasure unit;
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;
    @Column(nullable = false)
    private boolean active;

    protected Lot() {}
    public Lot(GoodsReceipt receipt, GoodsReceiptItem item, String lotNumber, Instant receivedAt) {
        this.organization = receipt.getOrganization();
        this.company = receipt.getCompany();
        this.branch = receipt.getBranch();
        this.producer = receipt.getProducer();
        this.product = item.getProduct();
        this.goodsReceipt = receipt;
        this.goodsReceiptItem = item;
        this.lotNumber = lotNumber;
        this.receivedQuantity = item.getQuantity();
        this.unit = item.getUnit();
        this.receivedAt = receivedAt;
        this.active = true;
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Producer getProducer() { return producer; }
    public Product getProduct() { return product; }
    public GoodsReceipt getGoodsReceipt() { return goodsReceipt; }
    public GoodsReceiptItem getGoodsReceiptItem() { return goodsReceiptItem; }
    public String getLotNumber() { return lotNumber; }
    public BigDecimal getReceivedQuantity() { return receivedQuantity; }
    public UnitOfMeasure getUnit() { return unit; }
    public Instant getReceivedAt() { return receivedAt; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }
}
