package com.halerp.backend.hks.application;

/** Thrown when switching an HKS account to READ_WRITE without the caller's own current password, or with a wrong one. */
public final class HksModeConfirmationException extends RuntimeException {
    public HksModeConfirmationException() { super("Current password confirmation required"); }
}
