package com.apidesign.auth.error;

public class EmailAlreadyExists extends RuntimeException {
    public EmailAlreadyExists(String email) {
        super("Email already registered: " + email);
    }
}
