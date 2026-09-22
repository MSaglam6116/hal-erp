package com.halerp.backend.hks.domain;

/** Local HAL lifecycle only; not a remote HKS status enum. */
public enum HksKunyeStatus {
    DISCOVERED,
    VERIFIED,
    ACTIVE,
    EXHAUSTED,
    REQUIRES_REVIEW,
    SUPERSEDED
}
