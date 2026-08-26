package com.halerp.backend.financial.application;

public class InvalidFinancialTransactionStateException extends RuntimeException {
    public InvalidFinancialTransactionStateException(String message) { super(message); }
}
