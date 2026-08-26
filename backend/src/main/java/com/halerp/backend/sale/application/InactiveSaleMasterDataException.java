package com.halerp.backend.sale.application;

import java.util.UUID;

public class InactiveSaleMasterDataException extends RuntimeException {
    public InactiveSaleMasterDataException(String type, UUID id) {
        super(type + " is inactive and cannot be used for this sale: " + id);
    }
}
