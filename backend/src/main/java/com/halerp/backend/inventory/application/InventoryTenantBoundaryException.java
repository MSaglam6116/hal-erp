package com.halerp.backend.inventory.application;

public class InventoryTenantBoundaryException extends RuntimeException {
    public InventoryTenantBoundaryException(String message) {
        super(message);
    }
}
