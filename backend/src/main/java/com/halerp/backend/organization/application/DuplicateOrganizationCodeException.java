package com.halerp.backend.organization.application;

public class DuplicateOrganizationCodeException extends RuntimeException {
    public DuplicateOrganizationCodeException(String code) {
        super("Organization code already exists: " + code);
    }
}
