package com.halerp.backend.user.application;

public class UserAccessConflictException extends RuntimeException {
    public UserAccessConflictException(String message) { super(message); }
}
