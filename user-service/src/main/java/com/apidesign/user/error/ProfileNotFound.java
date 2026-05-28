package com.apidesign.user.error;

public class ProfileNotFound extends RuntimeException {
    public ProfileNotFound(Long authUserId) {
        super("Profile not found for authUserId=" + authUserId);
    }
}
