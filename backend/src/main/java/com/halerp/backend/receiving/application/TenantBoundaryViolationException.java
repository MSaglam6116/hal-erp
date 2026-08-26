package com.halerp.backend.receiving.application;

public class TenantBoundaryViolationException extends RuntimeException {
    public TenantBoundaryViolationException(String message) { super(message); }
}
