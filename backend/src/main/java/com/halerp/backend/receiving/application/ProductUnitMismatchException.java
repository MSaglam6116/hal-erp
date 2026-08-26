package com.halerp.backend.receiving.application;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.util.UUID;

public class ProductUnitMismatchException extends RuntimeException {
    public ProductUnitMismatchException(UUID productId, UnitOfMeasure expected, UnitOfMeasure actual) {
        super("Product " + productId + " requires unit " + expected + " but received " + actual);
    }
}
