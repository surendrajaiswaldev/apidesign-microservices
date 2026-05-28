package com.apidesign.user.dto;

import java.time.Instant;

public record UserProfileResponse(
        Long id,
        Long authUserId,
        String firstName,
        String lastName,
        String phone,
        String addressLine,
        String city,
        String country,
        Instant createdAt,
        Instant updatedAt) {}
