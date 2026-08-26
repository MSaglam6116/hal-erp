package com.halerp.backend.organization.application;

import java.util.UUID;

public class DuplicateBranchCodeException extends RuntimeException {
    public DuplicateBranchCodeException(UUID companyId, String code) {
        super("Branch code already exists for company " + companyId + ": " + code);
    }
}
