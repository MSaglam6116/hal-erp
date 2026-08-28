package com.halerp.backend.inventory.application;
public class StockAdjustmentConflictException extends RuntimeException {
    public StockAdjustmentConflictException(String message) { super(message); }
}
