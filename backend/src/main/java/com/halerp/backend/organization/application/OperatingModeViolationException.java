package com.halerp.backend.organization.application;

import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.OperatingModePolicy;

public class OperatingModeViolationException extends RuntimeException {
    public OperatingModeViolationException(BusinessMode mode, OperatingModePolicy policy) {
        super("Transaction mode " + mode + " is not allowed by branch policy " + policy);
    }
}
