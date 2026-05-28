package com.apidesign.auth.error;

public class InvalidCredentials extends RuntimeException {
    public InvalidCredentials() {
        super("Invalid email or password");
    }

    public InvalidCredentials(String message) {
        super(message);
    }
}
