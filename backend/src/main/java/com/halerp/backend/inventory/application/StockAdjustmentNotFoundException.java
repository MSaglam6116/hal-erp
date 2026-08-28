package com.halerp.backend.inventory.application;
import java.util.UUID;
public class StockAdjustmentNotFoundException extends RuntimeException {
    public StockAdjustmentNotFoundException(UUID id) { super("Stock adjustment not found: " + id); }
}
