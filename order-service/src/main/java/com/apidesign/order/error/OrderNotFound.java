package com.apidesign.order.error;

public class OrderNotFound extends RuntimeException {
    public OrderNotFound(Long id) {
        super("Order not found: id=" + id);
    }
}
