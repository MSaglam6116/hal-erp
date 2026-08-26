package com.halerp.backend.user.application;

public class InvalidUserBranchException extends RuntimeException {
    public InvalidUserBranchException() { super("A selected branch belongs to another organization"); }
}
