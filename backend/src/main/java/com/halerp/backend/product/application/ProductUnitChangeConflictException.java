package com.halerp.backend.product.application;

public class ProductUnitChangeConflictException extends RuntimeException {
    public ProductUnitChangeConflictException() {
        super("Operasyon geçmişi bulunan ürünün varsayılan birimi değiştirilemez.");
    }
}
