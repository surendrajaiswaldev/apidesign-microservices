package com.apidesign.product.dto;

import java.math.BigDecimal;

public record CreateProductRequest(
        String name,
        String description,
        String sku,
        BigDecimal price,
        Integer stockQuantity,
        String category) {}
