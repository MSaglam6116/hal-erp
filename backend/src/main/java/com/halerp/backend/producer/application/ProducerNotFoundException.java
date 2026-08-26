package com.halerp.backend.producer.application;

import java.util.UUID;

public class ProducerNotFoundException extends RuntimeException {
    public ProducerNotFoundException(UUID id) { super("Producer not found: " + id); }
}
