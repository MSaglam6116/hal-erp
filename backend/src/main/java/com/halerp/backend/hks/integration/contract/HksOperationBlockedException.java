package com.halerp.backend.hks.integration.contract;

public final class HksOperationBlockedException extends RuntimeException {
    public HksOperationBlockedException() {
        super("HKS mutation is unavailable in READ_ONLY integration mode");
    }
}
