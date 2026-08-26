package com.halerp.backend.sale.application;

import java.util.UUID;

public class SaleNotFoundException extends RuntimeException {
    public SaleNotFoundException(UUID id) { super("Sale not found: " + id); }
}
