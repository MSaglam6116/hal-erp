package com.halerp.backend.consignment.application;

public class ConsignmentReceiptConflictException extends RuntimeException {
    public ConsignmentReceiptConflictException(String message) { super(message); }
    public static ConsignmentReceiptConflictException completion() {
        return new ConsignmentReceiptConflictException("Consignment receipt completion conflicts with existing inventory");
    }
    public static ConsignmentReceiptConflictException reversal() {
        return new ConsignmentReceiptConflictException("Consignment inventory is no longer safe to reverse");
    }
}
