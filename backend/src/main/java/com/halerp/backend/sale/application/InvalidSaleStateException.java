package com.halerp.backend.sale.application;

public class InvalidSaleStateException extends RuntimeException {
    public InvalidSaleStateException(String message) { super(message); }
}
