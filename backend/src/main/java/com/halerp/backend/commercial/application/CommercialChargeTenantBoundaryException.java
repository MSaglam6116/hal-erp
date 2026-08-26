package com.halerp.backend.commercial.application;

public class CommercialChargeTenantBoundaryException extends RuntimeException {
    public CommercialChargeTenantBoundaryException() {
        super("Commercial charge definition belongs to another organization");
    }
}
