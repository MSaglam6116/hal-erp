package com.halerp.backend.inventory.domain;

import com.halerp.backend.consignment.domain.ConsignmentReceipt;
import com.halerp.backend.consignment.domain.ConsignmentReceiptItem;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.onboarding.domain.OpeningInventoryRecord;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.receiving.domain.GoodsReceiptItem;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "lots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_lots_lot_number", columnNames = "lot_number"),
        @UniqueConstraint(name = "uk_lots_goods_receipt_item", columnNames = "goods_receipt_item_id")
})
public class Lot {
    private static final int MAX_SOURCE_ANCESTRY_DEPTH = 64;
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producer_id")
    private Producer producer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "goods_receipt_id")
    private GoodsReceipt goodsReceipt;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "goods_receipt_item_id")
    private GoodsReceiptItem goodsReceiptItem;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "consignment_receipt_id")
    private ConsignmentReceipt consignmentReceipt;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "consignment_receipt_item_id")
    private ConsignmentReceiptItem consignmentReceiptItem;
    @Enumerated(EnumType.STRING) @Column(name = "origin_type", nullable = false, length = 30)
    private LotOriginType originType;
    @Enumerated(EnumType.STRING)
    @Column(name = "acquisition_type", nullable = false, length = 20, updatable = false)
    private LotAcquisitionType acquisitionType;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "stock_adjustment_id")
    private StockAdjustment stockAdjustment;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "stock_transfer_id")
    private StockTransfer stockTransfer;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "source_lot_id")
    private Lot sourceLot;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "opening_inventory_id")
    private OpeningInventoryRecord openingInventory;
    @Column(name = "opening_unit_cost", precision = 19, scale = 4)
    private BigDecimal openingUnitCost;
    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT, writable = true)
    @Column(name = "lot_number", nullable = false, length = 100, updatable = false)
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
        this.originType = LotOriginType.GOODS_RECEIPT;
        this.acquisitionType = LotAcquisitionType.PURCHASE;
    }
    public Lot(ConsignmentReceipt receipt, ConsignmentReceiptItem item, String lotNumber, Instant receivedAt) {
        this.organization = receipt.getOrganization();
        this.company = receipt.getCompany();
        this.branch = receipt.getBranch();
        this.producer = receipt.getProducer();
        this.product = item.getProduct();
        this.consignmentReceipt = receipt;
        this.consignmentReceiptItem = item;
        this.lotNumber = lotNumber;
        this.receivedQuantity = item.getQuantity();
        this.unit = item.getUnit();
        this.receivedAt = receivedAt;
        this.active = true;
        this.originType = LotOriginType.CONSIGNMENT_RECEIPT;
        this.acquisitionType = LotAcquisitionType.CONSIGNMENT;
    }
    public Lot(StockAdjustment adjustment, String lotNumber, Instant receivedAt) {
        this.organization = adjustment.getOrganization(); this.company = adjustment.getCompany();
        this.branch = adjustment.getBranch(); this.product = adjustment.getProduct();
        this.stockAdjustment = adjustment; this.originType = LotOriginType.STOCK_ADJUSTMENT;
        this.acquisitionType = LotAcquisitionType.PURCHASE;
        this.lotNumber = lotNumber; this.receivedQuantity = adjustment.getQuantity();
        this.unit = adjustment.getUnit(); this.receivedAt = receivedAt; this.active = true;
    }
    public Lot(StockTransfer transfer, StockTransferItem item, Lot sourceLot, BigDecimal quantity,
               String lotNumber, Instant receivedAt) {
        this.organization = transfer.getOrganization(); this.company = transfer.getDestinationBranch().getCompany();
        this.branch = transfer.getDestinationBranch(); this.product = item.getProduct(); this.stockTransfer = transfer;
        this.sourceLot = sourceLot; this.originType = LotOriginType.STOCK_TRANSFER; this.lotNumber = lotNumber;
        this.acquisitionType = sourceLot.getAcquisitionType();
        this.producer = resolveTransferProducer(transfer, item, sourceLot);
        this.receivedQuantity = quantity; this.unit = item.getUnit(); this.receivedAt = receivedAt; this.active = true;
    }

    /**
     * Validates the complete source chain while preserving the actual immediate source lot. Purchase
     * ownership remains null; consignment ownership must resolve unambiguously to one receipt producer.
     */
    private static Producer resolveTransferProducer(StockTransfer transfer, StockTransferItem item, Lot sourceLot) {
        if (sourceLot == null) throw new IllegalArgumentException("Stock transfer source lot is required");
        UUID organizationId = transfer.getOrganization().getId();
        UUID productId = item.getProduct().getId();
        LotAcquisitionType acquisition = sourceLot.getAcquisitionType();
        Producer resolvedProducer = null;
        Set<UUID> seenIds = new HashSet<>();
        Set<Lot> seenObjects = Collections.newSetFromMap(new IdentityHashMap<>());
        Lot current = sourceLot;
        for (int depth = 0; current != null && depth < MAX_SOURCE_ANCESTRY_DEPTH; depth++) {
            if (!seenObjects.add(current) || (current.getId() != null && !seenIds.add(current.getId()))) {
                throw new IllegalArgumentException("Stock transfer source ancestry is cyclic");
            }
            if (!organizationId.equals(current.getOrganization().getId())
                    || !productId.equals(current.getProduct().getId())
                    || current.getAcquisitionType() != acquisition) {
                throw new IllegalArgumentException("Stock transfer source ancestry is inconsistent");
            }
            if (acquisition == LotAcquisitionType.CONSIGNMENT && current.getProducer() != null) {
                if (resolvedProducer != null && !resolvedProducer.getId().equals(current.getProducer().getId())) {
                    throw new IllegalArgumentException("Stock transfer source ancestry has ambiguous producers");
                }
                resolvedProducer = current.getProducer();
            }
            if (current.getOriginType() != LotOriginType.STOCK_TRANSFER) {
                if (acquisition == LotAcquisitionType.CONSIGNMENT
                        && (current.getOriginType() != LotOriginType.CONSIGNMENT_RECEIPT || resolvedProducer == null)) {
                    throw new IllegalArgumentException("Consignment transfer ancestry has no authoritative producer");
                }
                return acquisition == LotAcquisitionType.CONSIGNMENT ? resolvedProducer : null;
            }
            current = current.getSourceLot();
        }
        throw new IllegalArgumentException("Stock transfer source ancestry is broken or exceeds the supported depth");
    }
    public Lot(OpeningInventoryRecord opening, String lotNumber, Instant receivedAt) {
        this.organization = opening.getOrganization(); this.company = opening.getCompany();
        this.branch = opening.getBranch(); this.product = opening.getProduct();
        this.openingInventory = opening; this.openingUnitCost = opening.getUnitCost();
        this.originType = LotOriginType.OPENING_INVENTORY; this.lotNumber = lotNumber;
        this.acquisitionType = LotAcquisitionType.PURCHASE;
        this.receivedQuantity = opening.getQuantity(); this.unit = opening.getUnit();
        this.receivedAt = receivedAt; this.active = true;
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Company getCompany() { return company; }
    public Branch getBranch() { return branch; }
    public Producer getProducer() { return producer; }
    public Product getProduct() { return product; }
    public GoodsReceipt getGoodsReceipt() { return goodsReceipt; }
    public GoodsReceiptItem getGoodsReceiptItem() { return goodsReceiptItem; }
    public ConsignmentReceipt getConsignmentReceipt() { return consignmentReceipt; }
    public ConsignmentReceiptItem getConsignmentReceiptItem() { return consignmentReceiptItem; }
    public LotOriginType getOriginType() { return originType; }
    public LotAcquisitionType getAcquisitionType() { return acquisitionType; }
    public StockAdjustment getStockAdjustment() { return stockAdjustment; }
    public StockTransfer getStockTransfer() { return stockTransfer; }
    public Lot getSourceLot() { return sourceLot; }
    public OpeningInventoryRecord getOpeningInventory() { return openingInventory; }
    public BigDecimal getOpeningUnitCost() { return openingUnitCost; }
    public String getLotNumber() { return lotNumber; }
    public BigDecimal getReceivedQuantity() { return receivedQuantity; }
    public UnitOfMeasure getUnit() { return unit; }
    public Instant getReceivedAt() { return receivedAt; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }
}
