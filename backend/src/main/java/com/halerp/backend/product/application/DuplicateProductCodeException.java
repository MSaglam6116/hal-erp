package com.halerp.backend.product.application;

import java.util.UUID;

public class DuplicateProductCodeException extends RuntimeException {
    public DuplicateProductCodeException(UUID organizationId, String code) {
        super("Product code already exists for organization " + organizationId + ": " + code);
    }
}
