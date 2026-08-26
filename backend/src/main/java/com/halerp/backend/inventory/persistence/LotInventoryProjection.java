package com.halerp.backend.inventory.persistence;

import java.math.BigDecimal;

public interface LotInventoryProjection {
    BigDecimal getTotalReceived();
    BigDecimal getTotalOutgoing();
    BigDecimal getRemainingQuantity();
}
