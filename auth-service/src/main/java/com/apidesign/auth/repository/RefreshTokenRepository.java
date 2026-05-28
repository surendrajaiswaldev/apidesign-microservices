package com.apidesign.auth.repository;

import com.apidesign.auth.entity.RefreshToken;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RefreshTokenRepository extends R2dbcRepository<RefreshToken, Long> {

    Mono<RefreshToken> findByTokenHash(String tokenHash);

    Flux<RefreshToken> findByFamilyId(UUID familyId);

    @Modifying
    @Query("UPDATE refresh_tokens SET revoked = true WHERE family_id = :familyId")
    Mono<Integer> revokeFamily(UUID familyId);
}
