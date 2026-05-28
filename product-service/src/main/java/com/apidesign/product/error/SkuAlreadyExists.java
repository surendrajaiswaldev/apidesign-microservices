package com.apidesign.product.error;

public class SkuAlreadyExists extends RuntimeException {
    public SkuAlreadyExists(String sku) {
        super("SKU already exists: " + sku);
    }
}
