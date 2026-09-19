package com.halerp.backend.auth.application;

import java.time.Duration;

public class TooManyLoginAttemptsException extends RuntimeException {
    private final Duration retryAfter;

    public TooManyLoginAttemptsException(Duration retryAfter) {
        super("Too many failed login attempts");
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() { return retryAfter; }

    public long retryAfterSeconds() { return Math.max(1, retryAfter.toSeconds() + (retryAfter.toMillisPart() > 0 ? 1 : 0)); }
}
