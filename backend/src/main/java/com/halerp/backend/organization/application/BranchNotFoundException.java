package com.halerp.backend.organization.application;

import java.util.UUID;

public class BranchNotFoundException extends RuntimeException {
    public BranchNotFoundException(UUID id) {
        super("Branch not found: " + id);
    }
}
