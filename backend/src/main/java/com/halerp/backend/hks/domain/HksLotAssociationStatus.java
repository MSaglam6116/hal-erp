package com.halerp.backend.hks.domain;

/** Local HAL lifecycle only; describes provenance coverage, never a remote HKS status. */
public enum HksLotAssociationStatus {
    ACTIVE,
    RELEASED,
    CORRECTED
}
