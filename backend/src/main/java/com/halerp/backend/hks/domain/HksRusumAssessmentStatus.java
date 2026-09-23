package com.halerp.backend.hks.domain;

/**
 * Lifecycle status of an {@link HksRusumAssessment} record itself, independent of its
 * {@link HksRusumOutcome}. ACTIVE is the normal state.
 *
 * <p>REVERSED means the underlying {@link HksKunyeAllocation} was reversed (its sale was cancelled)
 * <strong>and</strong> it was safe to conclude locally: HKS never received, or is conclusively known
 * to have rejected, the notification behind this assessment (see
 * {@code HksRusumCalculationService#reverseForAllocation}).
 *
 * <p>REVERSAL_NEEDS_REVIEW means the underlying allocation was reversed but the notification's fate
 * with HKS was CONFIRMED, still SENDING, or UNKNOWN_OUTCOME at that moment - an official obligation
 * may already exist. A local Sale cancellation must never silently erase or misrepresent that, and
 * this phase implements no verified official counter-notification/refund contract, so it fails
 * closed to manual review instead of auto-reversing.
 *
 * <p>In both cases the calculation snapshot (outcome, amounts, rate) is preserved unchanged - only
 * the status (and, for review cases, {@code reversalReason}) changes, so history is never
 * destroyed.</p>
 */
public enum HksRusumAssessmentStatus {
    ACTIVE,
    REVERSED,
    REVERSAL_NEEDS_REVIEW
}
