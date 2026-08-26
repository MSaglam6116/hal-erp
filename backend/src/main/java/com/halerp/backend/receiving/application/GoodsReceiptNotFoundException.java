package com.halerp.backend.receiving.application;

import java.util.UUID;

public class GoodsReceiptNotFoundException extends RuntimeException {
    public GoodsReceiptNotFoundException(UUID id) { super("Goods receipt not found: " + id); }
}
