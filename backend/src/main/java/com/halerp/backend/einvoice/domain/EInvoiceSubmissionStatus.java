package com.halerp.backend.einvoice.domain;

/**
 * PENDING/PROCESSING/SUCCESS/FAILED/RETRY_WAIT mirror the future integration job status set from
 * AGENTS.md (the send pipeline's own mechanics). CANCELLED is a distinct, later business state - a
 * document that succeeded and was explicitly voided afterward, per AGENTS.md's "prefer cancellation
 * over deletion" rule - not a dispatch failure.
 */
public enum EInvoiceSubmissionStatus { PENDING, PROCESSING, SUCCESS, FAILED, RETRY_WAIT, CANCELLED }
