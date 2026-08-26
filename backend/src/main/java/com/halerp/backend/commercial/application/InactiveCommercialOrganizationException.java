package com.halerp.backend.commercial.application;

import java.util.UUID;

public class InactiveCommercialOrganizationException extends RuntimeException {
    public InactiveCommercialOrganizationException(UUID organizationId) {
        super("Organization is inactive: " + organizationId);
    }
}
