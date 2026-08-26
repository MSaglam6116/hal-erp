package com.halerp.backend.sale.application;

import java.math.BigDecimal;
import java.util.UUID;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(UUID productId, String productCode, BigDecimal requested, BigDecimal available) {
        super("Insufficient stock for product " + productId + " (" + productCode + "): requested "
                + requested.toPlainString() + ", available " + available.toPlainString());
    }
}
