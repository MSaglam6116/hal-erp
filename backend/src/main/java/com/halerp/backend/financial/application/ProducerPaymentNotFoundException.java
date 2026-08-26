package com.halerp.backend.financial.application;

import java.util.UUID;

public class ProducerPaymentNotFoundException extends RuntimeException {
    public ProducerPaymentNotFoundException(UUID id) { super("Producer payment not found: " + id); }
}
