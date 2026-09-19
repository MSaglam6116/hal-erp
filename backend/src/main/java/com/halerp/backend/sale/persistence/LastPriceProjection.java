package com.halerp.backend.sale.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Latest completed sale line of one product and unit for a customer. */
public interface LastPriceProjection {
    UUID getProductId();
    String getUnit();
    BigDecimal getUnitPrice();
    LocalDate getSaleDate();
    String getSaleNumber();
}
