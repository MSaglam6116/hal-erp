package com.halerp.backend.settlement.application;

public class InvalidProducerSettlementStateException extends RuntimeException {
    public InvalidProducerSettlementStateException(String message) { super(message); }
}
