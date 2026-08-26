package com.halerp.backend.sale.application;

public class SaleCompletionConflictException extends RuntimeException {
    public SaleCompletionConflictException() { super("Sale completion conflicted with another operation"); }
}
