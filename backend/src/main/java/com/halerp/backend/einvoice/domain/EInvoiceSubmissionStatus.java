package com.halerp.backend.einvoice.domain;

/**
 * PENDING/PROCESSING/SUCCESS/FAILED/RETRY_WAIT mirror the send pipeline. CANCELLATION_PENDING is a
 * durable, token-owned claim across the provider boundary; it deliberately remains non-terminal when
 * the remote outcome is uncertain. CANCELLED is the later confirmed business state, not a dispatch
 * failure.
 */
public enum EInvoiceSubmissionStatus {
    PENDING, PROCESSING, SUCCESS, FAILED, RETRY_WAIT, CANCELLATION_PENDING, CANCELLED
}
