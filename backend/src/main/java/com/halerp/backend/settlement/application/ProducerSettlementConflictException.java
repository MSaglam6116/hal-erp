package com.halerp.backend.settlement.application;

public class ProducerSettlementConflictException extends RuntimeException {
    public ProducerSettlementConflictException(String message) { super(message); }
    public static ProducerSettlementConflictException recalculation() {
        return new ProducerSettlementConflictException(
                "A consignment sale portion selected for this settlement was just claimed by another settlement");
    }
    public static ProducerSettlementConflictException confirmation() {
        return new ProducerSettlementConflictException("Producer settlement confirmation conflicts with the financial ledger");
    }
    public static ProducerSettlementConflictException reversal() {
        return new ProducerSettlementConflictException("Producer settlement reversal conflicts with the financial ledger");
    }
}
