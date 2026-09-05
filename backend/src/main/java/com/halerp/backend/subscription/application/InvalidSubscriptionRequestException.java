package com.halerp.backend.subscription.application;

public class InvalidSubscriptionRequestException extends RuntimeException {
    public InvalidSubscriptionRequestException(String message) { super(message); }
}
