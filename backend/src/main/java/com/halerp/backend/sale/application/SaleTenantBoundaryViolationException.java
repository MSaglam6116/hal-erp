package com.halerp.backend.sale.application;

public class SaleTenantBoundaryViolationException extends RuntimeException {
    public SaleTenantBoundaryViolationException(String message) { super(message); }
}
