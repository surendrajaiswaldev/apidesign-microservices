package com.apidesign.product.error;

public class InsufficientStock extends RuntimeException {
    public InsufficientStock(Long productId, Integer requested) {
        super("Insufficient stock for product id=" + productId + " (requested=" + requested + ")");
    }
}
