package com.halerp.backend.financial.application;

import java.util.UUID;

public class CollectionNotFoundException extends RuntimeException {
    public CollectionNotFoundException(UUID id) { super("Customer collection not found: " + id); }
}
