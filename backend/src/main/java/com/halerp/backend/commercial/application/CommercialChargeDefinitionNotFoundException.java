package com.halerp.backend.commercial.application;

import java.util.UUID;

public class CommercialChargeDefinitionNotFoundException extends RuntimeException {
    public CommercialChargeDefinitionNotFoundException(UUID id) { super("Commercial charge definition not found: " + id); }
}
