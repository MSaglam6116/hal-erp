package com.halerp.backend.inventory.persistence;

import java.math.BigDecimal;
import java.util.UUID;

public interface LotRemainingProjection {
    UUID getLotId();
    BigDecimal getRemainingQuantity();
}
