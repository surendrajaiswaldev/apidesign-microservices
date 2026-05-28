package com.apidesign.user.controller;

import com.apidesign.user.dto.UpdateProfileRequest;
import com.apidesign.user.dto.UserProfileResponse;
import com.apidesign.user.service.UserProfileService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/users")
public class UserProfileController {

    private final UserProfileService service;

    public UserProfileController(UserProfileService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public Mono<UserProfileResponse> getMe(@AuthenticationPrincipal Long authUserId) {
        return service.getMyProfile(authUserId);
    }

    @PutMapping("/me")
    public Mono<UserProfileResponse> putMe(
            @AuthenticationPrincipal Long authUserId,
            @RequestBody UpdateProfileRequest request) {
        return service.upsertMyProfile(authUserId, request);
    }

    @GetMapping("/{authUserId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<UserProfileResponse> getByAuthUserId(@PathVariable Long authUserId) {
        return service.getProfile(authUserId);
    }
}
