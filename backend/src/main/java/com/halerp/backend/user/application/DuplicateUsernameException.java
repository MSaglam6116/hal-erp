package com.halerp.backend.user.application;

public class DuplicateUsernameException extends RuntimeException {
    public DuplicateUsernameException(String username) { super("Username already exists: " + username); }
}
