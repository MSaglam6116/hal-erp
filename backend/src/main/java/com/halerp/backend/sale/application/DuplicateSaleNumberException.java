package com.halerp.backend.sale.application;

import java.util.UUID;

public class DuplicateSaleNumberException extends RuntimeException {
    public DuplicateSaleNumberException(UUID branchId, String number) {
        super("Sale number already exists for branch " + branchId + ": " + number);
    }
}
