package com.halerp.backend.commercial.application;

import java.util.UUID;

public class InactiveCommercialChargeException extends RuntimeException {
    public InactiveCommercialChargeException(UUID definitionId) {
        super("Commercial charge definition is inactive: " + definitionId);
    }
}
