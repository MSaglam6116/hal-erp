package com.halerp.backend.receiving.application;

public class InvalidGoodsReceiptStateException extends RuntimeException {
    public InvalidGoodsReceiptStateException(String message) { super(message); }
}
