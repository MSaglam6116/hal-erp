package com.halerp.backend.receiving.application;

public class ReceiptCompletionConflictException extends RuntimeException {
    public ReceiptCompletionConflictException() {
        super("Goods receipt completion conflicted with another operation");
    }
}
