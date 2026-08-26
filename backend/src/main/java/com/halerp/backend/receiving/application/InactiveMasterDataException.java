package com.halerp.backend.receiving.application;

import java.util.UUID;

public class InactiveMasterDataException extends RuntimeException {
    public InactiveMasterDataException(String resourceType, UUID id) {
        super(resourceType + " is inactive and cannot be used for a new goods receipt: " + id);
    }
}
