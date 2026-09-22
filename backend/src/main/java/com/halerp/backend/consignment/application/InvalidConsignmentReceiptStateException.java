package com.halerp.backend.consignment.application;

public class InvalidConsignmentReceiptStateException extends RuntimeException {
    public InvalidConsignmentReceiptStateException(String message) { super(message); }
}
