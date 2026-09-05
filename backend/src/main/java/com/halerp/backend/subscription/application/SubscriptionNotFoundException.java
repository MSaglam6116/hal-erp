package com.halerp.backend.subscription.application;

import java.util.UUID;

public class SubscriptionNotFoundException extends RuntimeException {
    public SubscriptionNotFoundException(UUID organizationId) {
        super("Organization subscription not found: " + organizationId);
    }
}
