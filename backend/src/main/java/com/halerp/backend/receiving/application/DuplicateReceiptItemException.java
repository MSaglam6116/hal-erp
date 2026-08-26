package com.halerp.backend.receiving.application;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.util.UUID;

public class DuplicateReceiptItemException extends RuntimeException {
    public DuplicateReceiptItemException(UUID productId, UnitOfMeasure unit) {
        super("Duplicate goods receipt item for product " + productId + " and unit " + unit);
    }
}
