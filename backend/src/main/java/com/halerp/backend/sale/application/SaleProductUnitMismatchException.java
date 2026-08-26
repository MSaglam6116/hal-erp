package com.halerp.backend.sale.application;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.util.UUID;

public class SaleProductUnitMismatchException extends RuntimeException {
    public SaleProductUnitMismatchException(UUID productId, UnitOfMeasure expected, UnitOfMeasure actual) {
        super("Product " + productId + " requires unit " + expected + " but sale uses " + actual);
    }
}
