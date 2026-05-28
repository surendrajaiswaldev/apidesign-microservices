package com.apidesign.user.dto;

public record UpdateProfileRequest(
        String firstName,
        String lastName,
        String phone,
        String addressLine,
        String city,
        String country) {}
