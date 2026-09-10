package com.halerp.backend.subscription.application;

import org.springframework.http.HttpStatus;

public class SubscriptionOrderException extends RuntimeException {
    private final HttpStatus status;
    public SubscriptionOrderException(HttpStatus status, String message) { super(message); this.status = status; }
    public HttpStatus getStatus() { return status; }
}
