package com.halerp.backend.audit.application;

public class InvalidAuditFilterException extends RuntimeException {
    public InvalidAuditFilterException(String message) { super(message); }
}
