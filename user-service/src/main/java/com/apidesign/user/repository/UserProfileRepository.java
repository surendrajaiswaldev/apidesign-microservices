package com.apidesign.user.repository;

import com.apidesign.user.entity.UserProfile;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

public interface UserProfileRepository extends R2dbcRepository<UserProfile, Long> {

    Mono<UserProfile> findByAuthUserId(Long authUserId);
}
