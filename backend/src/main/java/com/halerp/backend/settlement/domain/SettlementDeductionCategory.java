package com.halerp.backend.settlement.domain;

/**
 * Classification of a non-commission {@link SettlementDeduction} line. Deliberately does not
 * include a "statutory rüsum" category: whether an HKS rüsum estimate (Phase 5E) is a confirmed,
 * contractually-deductible liability of this specific business relationship is unverified (legal
 * liability, actual assessment and payment obligation are established independently - see
 * {@code HksRusumAssessment}), so no automatic or suggested rüsum deduction exists. An operator who
 * has independently confirmed such a deduction records it under OTHER with a description.
 */
public enum SettlementDeductionCategory {
    /** A documented contractual operating expense agreed with the producer (e.g. transport, packing). */
    CONTRACTUAL_EXPENSE,
    /** Any other documented deduction not covered by a more specific category. */
    OTHER
}
