package com.apidesign.product.error;

public class ProductNotFound extends RuntimeException {
    public ProductNotFound(Long id) {
        super("Product not found: id=" + id);
    }
}
