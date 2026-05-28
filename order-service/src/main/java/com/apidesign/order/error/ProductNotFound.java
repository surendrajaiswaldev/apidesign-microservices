package com.apidesign.order.error;

public class ProductNotFound extends RuntimeException {
    public ProductNotFound(Long productId) {
        super("Product not found: id=" + productId);
    }
}
