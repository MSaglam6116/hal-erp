package com.halerp.backend.inventory.application;

import java.util.UUID;

public class LotNotFoundException extends RuntimeException {
    public LotNotFoundException(UUID id) { super("Lot not found: " + id); }
}
