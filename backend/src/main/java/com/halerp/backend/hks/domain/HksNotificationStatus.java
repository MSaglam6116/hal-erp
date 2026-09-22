package com.halerp.backend.hks.domain;

public enum HksNotificationStatus {
    DRAFT,
    READY,
    SENDING,
    RETRY_WAIT,
    CONFIRMED,
    FAILED_FINAL,
    UNKNOWN_OUTCOME,
    REQUIRES_REVIEW,
    CANCELLED_BEFORE_SEND
}
