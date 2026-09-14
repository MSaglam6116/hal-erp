package com.halerp.backend.sale.application;

import java.math.BigDecimal;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.shared.domain.UnitOfMeasure;

public class InsufficientStockException extends RuntimeException {
    private final String productLabel;
    private final UnitOfMeasure unit;
    private final BigDecimal requested;
    private final BigDecimal available;

    public InsufficientStockException(Product product, UnitOfMeasure unit, BigDecimal requested, BigDecimal available) {
        super("Insufficient stock for product " + product.getId() + " (" + product.getCode() + "): requested "
                + requested.toPlainString() + ", available " + available.toPlainString());
        var official = product.getOfficialVariant();
        this.productLabel = official == null ? product.getName() : official.displayName();
        this.unit = unit;
        this.requested = requested;
        this.available = available;
    }

    public String getProductLabel() { return productLabel; }
    public UnitOfMeasure getUnit() { return unit; }
    public BigDecimal getRequested() { return requested; }
    public BigDecimal getAvailable() { return available; }

    public String userMessage() {
        String label = switch (unit) {
            case KG -> "KG"; case PIECE -> "Adet"; case CRATE -> "Kasa";
            case BOX -> "Kutu"; case BAG -> "Çuval"; case BUNCH -> "Demet";
        };
        return productLabel + " için yeterli stok bulunmuyor.\nTalep edilen: "
                + requested.stripTrailingZeros().toPlainString() + " " + label + "\nKullanılabilir: "
                + available.stripTrailingZeros().toPlainString() + " " + label;
    }
}
