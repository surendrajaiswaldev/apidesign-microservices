package com.apidesign.auth.error;

public class RefreshReuseDetected extends RuntimeException {

    private final Long credentialId;

    public RefreshReuseDetected(Long credentialId) {
        super("Refresh token reuse detected; family revoked");
        this.credentialId = credentialId;
    }

    public Long getCredentialId() {
        return credentialId;
    }
}
