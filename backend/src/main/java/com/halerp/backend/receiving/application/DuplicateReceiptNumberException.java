package com.halerp.backend.receiving.application;

import java.util.UUID;

public class DuplicateReceiptNumberException extends RuntimeException {
    public DuplicateReceiptNumberException(UUID branchId, String receiptNumber) {
        super("Receipt number already exists for branch " + branchId + ": " + receiptNumber);
    }
}
