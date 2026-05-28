package com.apidesign.auth.repository;

import com.apidesign.auth.entity.Credential;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

public interface CredentialRepository extends R2dbcRepository<Credential, Long> {

    Mono<Credential> findByEmail(String email);

    Mono<Boolean> existsByEmail(String email);
}
