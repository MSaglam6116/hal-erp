package com.halerp.backend.financial.application;

import java.util.UUID;

public class MissingPurchaseCostException extends RuntimeException {
    public MissingPurchaseCostException(UUID itemId) {
        super("Goods receipt item requires unit cost before completion: " + itemId);
    }
}
