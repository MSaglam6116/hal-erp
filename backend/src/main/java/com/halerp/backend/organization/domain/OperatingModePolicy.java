package com.halerp.backend.organization.domain;

/** Administrative policy controlling which inbound transaction aggregates a branch may use. */
public enum OperatingModePolicy {
    TRADER_ONLY,
    COMMISSION_AGENT_ONLY,
    MIXED
}
