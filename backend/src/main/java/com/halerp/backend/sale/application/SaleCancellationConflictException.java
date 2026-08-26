package com.halerp.backend.sale.application;

public class SaleCancellationConflictException extends RuntimeException {
    public SaleCancellationConflictException() { super("Sale cancellation conflicted with another operation"); }
}
