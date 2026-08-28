package com.halerp.backend.receiving.application;

public class GoodsReceiptReversalConflictException extends RuntimeException {
    public GoodsReceiptReversalConflictException() {
        super("Goods receipt cannot be reversed because its inventory was consumed or reversal already exists");
    }
}
