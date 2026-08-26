package com.halerp.backend.financial.application;

public class FinancialTenantBoundaryException extends RuntimeException {
    public FinancialTenantBoundaryException() { super("Financial party does not belong to the business organization"); }
}
