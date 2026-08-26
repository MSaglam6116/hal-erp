package com.halerp.backend.financial.application;

public class DuplicateFinancialMovementException extends RuntimeException {
    public DuplicateFinancialMovementException() { super("Financial movement already exists for this business event"); }
}
