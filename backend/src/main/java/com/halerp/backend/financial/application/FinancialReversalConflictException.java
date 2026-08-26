package com.halerp.backend.financial.application;

public class FinancialReversalConflictException extends RuntimeException {
    public FinancialReversalConflictException() { super("Financial movement cannot be reversed for this business event"); }
}
