package com.halerp.backend.consignment.application;

import java.util.UUID;

public class ConsignmentReceiptNotFoundException extends RuntimeException {
    public ConsignmentReceiptNotFoundException(UUID id) { super("Consignment receipt not found: " + id); }
}
