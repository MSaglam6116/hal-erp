package com.halerp.backend.settlement.domain;

/**
 * Lifecycle of a {@link ProducerConsignmentSettlement} (icmal). DRAFT is freely recalculable and
 * posts nothing to the financial ledger. CONFIRMED freezes the calculation snapshot and posts the
 * one-time {@code PRODUCER_SETTLEMENT} financial movement. REVERSED compensates a CONFIRMED
 * settlement (its lines are released so the underlying sale portions become eligible again).
 * NEEDS_REVIEW means a CONFIRMED settlement's underlying evidence changed after confirmation (a
 * settled sale was later cancelled) - the settlement is never silently reversed or edited in that
 * case; a human must resolve it, since the already-posted producer payable may or may not still be
 * warranted.
 */
public enum ProducerSettlementStatus {
    DRAFT,
    CONFIRMED,
    REVERSED,
    NEEDS_REVIEW
}
