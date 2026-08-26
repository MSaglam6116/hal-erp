package com.halerp.backend.sale.application;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.util.UUID;

public class DuplicateSaleItemException extends RuntimeException {
    public DuplicateSaleItemException(UUID productId, UnitOfMeasure unit) {
        super("Duplicate sale item for product " + productId + " and unit " + unit);
    }
}
