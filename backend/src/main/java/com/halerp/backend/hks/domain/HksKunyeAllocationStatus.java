package com.halerp.backend.hks.domain;

/**
 * Local HAL lifecycle only. {@code SUBMISSION_PENDING}/notification-linked states are deliberately
 * absent here — they require the Phase 5D HKS sales write-notification pipeline, which does not
 * exist yet and must not be implemented as part of this allocation foundation.
 */
public enum HksKunyeAllocationStatus {
    RESERVED,
    CONFIRMED,
    RELEASED,
    REVERSED,
    REQUIRES_REVIEW
}
