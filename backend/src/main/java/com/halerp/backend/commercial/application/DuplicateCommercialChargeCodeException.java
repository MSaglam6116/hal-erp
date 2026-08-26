package com.halerp.backend.commercial.application;

public class DuplicateCommercialChargeCodeException extends RuntimeException {
    public DuplicateCommercialChargeCodeException(String code) {
        super("Commercial charge code already exists in this organization: " + code);
    }
}
