package com.apidesign.user.service;

import com.apidesign.user.dto.UpdateProfileRequest;
import com.apidesign.user.dto.UserProfileResponse;
import com.apidesign.user.entity.UserProfile;
import com.apidesign.user.error.ProfileNotFound;
import com.apidesign.user.repository.UserProfileRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class UserProfileService {

    private final UserProfileRepository repo;

    public UserProfileService(UserProfileRepository repo) {
        this.repo = repo;
    }

    public Mono<UserProfileResponse> getMyProfile(Long authUserId) {
        return getProfile(authUserId);
    }

    public Mono<UserProfileResponse> getProfile(Long authUserId) {
        if (authUserId == null) {
            return Mono.error(new IllegalArgumentException("authUserId is required"));
        }
        return repo.findByAuthUserId(authUserId)
                .switchIfEmpty(Mono.error(new ProfileNotFound(authUserId)))
                .map(UserProfileService::toResponse);
    }

    public Mono<UserProfileResponse> upsertMyProfile(Long authUserId, UpdateProfileRequest req) {
        if (authUserId == null) {
            return Mono.error(new IllegalArgumentException("authUserId is required"));
        }
        if (req == null) {
            return Mono.error(new IllegalArgumentException("request body is required"));
        }
        Instant now = Instant.now();
        return repo.findByAuthUserId(authUserId)
                .flatMap(existing -> {
                    applyNonNull(existing, req);
                    existing.setUpdatedAt(now);
                    return repo.save(existing);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    UserProfile fresh = UserProfile.builder()
                            .authUserId(authUserId)
                            .firstName(req.firstName())
                            .lastName(req.lastName())
                            .phone(req.phone())
                            .addressLine(req.addressLine())
                            .city(req.city())
                            .country(req.country())
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    return repo.save(fresh);
                }))
                .map(UserProfileService::toResponse);
    }

    private static void applyNonNull(UserProfile existing, UpdateProfileRequest req) {
        if (req.firstName() != null) existing.setFirstName(req.firstName());
        if (req.lastName() != null) existing.setLastName(req.lastName());
        if (req.phone() != null) existing.setPhone(req.phone());
        if (req.addressLine() != null) existing.setAddressLine(req.addressLine());
        if (req.city() != null) existing.setCity(req.city());
        if (req.country() != null) existing.setCountry(req.country());
    }

    private static UserProfileResponse toResponse(UserProfile p) {
        return new UserProfileResponse(
                p.getId(),
                p.getAuthUserId(),
                p.getFirstName(),
                p.getLastName(),
                p.getPhone(),
                p.getAddressLine(),
                p.getCity(),
                p.getCountry(),
                p.getCreatedAt(),
                p.getUpdatedAt());
    }
}
