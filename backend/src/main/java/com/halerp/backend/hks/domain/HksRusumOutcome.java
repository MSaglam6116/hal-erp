package com.halerp.backend.hks.domain;

/**
 * Outcome of a local hal rüsumu (wholesale market fee) calculation for one {@link HksKunyeAllocation}.
 * See {@link HksRusumAssessment} for the full picture, including {@link HksRusumAssessmentStatus},
 * which is orthogonal to this outcome (a REVERSED assessment keeps whatever outcome it last had).
 */
public enum HksRusumOutcome {
    /** A positive taxable base and rate were both resolved; see calculatedAmount. */
    CALCULATED,
    /** Confirmed exempt under a verified bildirim-type classification; see exemptionReason. */
    NOT_APPLICABLE,
    /**
     * A legally material input could not be resolved with confidence (unclassified bildirim type,
     * unknown in-hal/outside-hal location, no effective rate configured). Never a plausible default -
     * see reviewReason for exactly what evidence is missing.
     */
    NEEDS_REVIEW
}
