package com.halerp.backend.onboarding.domain;

public enum ImportType {
    CUSTOMER, PRODUCER, PRODUCT,
    CUSTOMER_OPENING_BALANCE, PRODUCER_OPENING_BALANCE, OPENING_INVENTORY;

    public boolean requiresAdoptionDate() {
        return this == CUSTOMER_OPENING_BALANCE || this == PRODUCER_OPENING_BALANCE
                || this == OPENING_INVENTORY;
    }
}
