package com.halerp.backend.sale.application;

public class InvalidSaleAmountException extends RuntimeException {
    public InvalidSaleAmountException() { super("Calculated sale amount exceeds the supported monetary range"); }
}
