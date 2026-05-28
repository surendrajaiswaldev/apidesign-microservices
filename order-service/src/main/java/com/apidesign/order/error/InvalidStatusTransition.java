package com.apidesign.order.error;

public class InvalidStatusTransition extends RuntimeException {
    public InvalidStatusTransition(String from, String to) {
        super("Invalid status transition: " + from + " -> " + to);
    }
}
