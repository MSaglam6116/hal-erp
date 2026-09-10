package com.halerp.backend.subscription.domain;

public enum SubscriptionOrderStatus {
    AWAITING_PAYMENT,
    PAYMENT_REPORTED,
    APPROVED,
    REJECTED,
    CANCELLED
}
