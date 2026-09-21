package com.halerp.backend.hks.domain;

public enum InboundShipmentStatus {
    DRAFT,
    REQUIRES_REVIEW,
    READY_FOR_VERIFICATION,
    VERIFIED,
    CONVERTED,
    CANCELLED
}
