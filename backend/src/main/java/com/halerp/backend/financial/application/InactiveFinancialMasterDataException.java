package com.halerp.backend.financial.application;

import java.util.UUID;

public class InactiveFinancialMasterDataException extends RuntimeException {
    public InactiveFinancialMasterDataException(String type, UUID id) {
        super(type + " is inactive and cannot be used for this financial transaction: " + id);
    }
}
