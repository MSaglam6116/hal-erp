package com.halerp.backend.settlement.application;

import java.util.UUID;

public class ProducerSettlementNotFoundException extends RuntimeException {
    public ProducerSettlementNotFoundException(UUID id) { super("Producer consignment settlement not found: " + id); }
}
