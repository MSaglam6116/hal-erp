package com.halerp.backend.receiving.application;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.UUID;

/** Stable physical receiving fields shared by purchase and consignment request DTOs. */
public interface InboundReceiptItemData {
    UUID productId();
    BigDecimal quantity();
    UnitOfMeasure unit();
    BigDecimal unitWeightKg();
    BigDecimal grossWeightKg();
    BigDecimal tareWeightKg();
    BigDecimal netWeightKg();
}
