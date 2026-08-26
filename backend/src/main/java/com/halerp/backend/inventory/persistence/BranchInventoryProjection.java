package com.halerp.backend.inventory.persistence;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.UUID;

public interface BranchInventoryProjection {
    UUID getProductId();
    String getProductCode();
    String getProductName();
    UnitOfMeasure getUnit();
    BigDecimal getTotalQuantity();
}
