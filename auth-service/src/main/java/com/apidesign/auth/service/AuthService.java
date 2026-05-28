package com.apidesign.auth.service;

import com.apidesign.auth.config.AppProperties;
import com.apidesign.auth.dto.LoginRequest;
import com.apidesign.auth.dto.RefreshRequest;
import com.apidesign.auth.dto.RegisterRequest;
import com.apidesign.auth.dto.TokenResponse;
import com.apidesign.auth.entity.Credential;
import com.apidesign.auth.entity.RefreshToken;
import com.apidesign.auth.error.EmailAlreadyExists;
import com.apidesign.auth.error.InvalidCredentials;
import com.apidesign.auth.error.RefreshReuseDetected;
import com.apidesign.auth.repository.CredentialRepository;
import com.apidesign.auth.repository.RefreshTokenRepository;
import com.apidesign.auth.security.JwtService;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final CredentialRepository credentialRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AppProperties props;
    private final TransactionalOperator tx;

    public AuthService(
            CredentialRepository credentialRepository,
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            BCryptPasswordEncoder passwordEncoder,
            AppProperties props,
            TransactionalOperator tx) {
        this.credentialRepository = credentialRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
        this.tx = tx;
    }

    public Mono<TokenResponse> register(RegisterRequest req) {
        if (req == null || req.email() == null || req.email().isBlank()
                || req.password() == null || req.password().isBlank()) {
            return Mono.error(new IllegalArgumentException("email and password are required"));
        }
        if (req.password().length() < 8) {
            return Mono.error(new IllegalArgumentException("password must be at least 8 characters"));
        }
        String email = req.email().trim().toLowerCase();

        Mono<TokenResponse> flow = credentialRepository.existsByEmail(email)
                .flatMap(exists -> {
                    if (Boolean.TRUE.equals(exists)) {
                        return Mono.<Credential>error(new EmailAlreadyExists(email));
                    }
                    Instant now = Instant.now();
                    Credential c = Credential.builder()
                            .email(email)
                            .passwordHash(passwordEncoder.encode(req.password()))
                            .roles("USER")
                            .enabled(true)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    return credentialRepository.save(c);
                })
                .flatMap(this::issueTokens);

        return tx.transactional(flow);
    }

    public Mono<TokenResponse> login(LoginRequest req) {
        if (req == null || req.email() == null || req.email().isBlank()
                || req.password() == null || req.password().isBlank()) {
            return Mono.error(new IllegalArgumentException("email and password are required"));
        }
        String email = req.email().trim().toLowerCase();
        return credentialRepository.findByEmail(email)
                .switchIfEmpty(Mono.error(new InvalidCredentials()))
                .flatMap(c -> {
                    if (!Boolean.TRUE.equals(c.getEnabled())) {
                        return Mono.<Credential>error(new InvalidCredentials("Account disabled"));
                    }
                    if (!passwordEncoder.matches(req.password(), c.getPasswordHash())) {
                        return Mono.<Credential>error(new InvalidCredentials());
                    }
                    return Mono.just(c);
                })
                .flatMap(this::issueTokens);
    }

    public Mono<TokenResponse> refresh(RefreshRequest req) {
        if (req == null || req.refreshToken() == null || req.refreshToken().isBlank()) {
            return Mono.error(new IllegalArgumentException("refreshToken is required"));
        }
        String raw = req.refreshToken();
        String hash = jwtService.hashToken(raw);

        Mono<TokenResponse> flow = refreshTokenRepository.findByTokenHash(hash)
                .switchIfEmpty(Mono.error(new InvalidCredentials("Refresh token not found")))
                .flatMap(existing -> {
                    if (Boolean.TRUE.equals(existing.getRevoked())) {
                        Long credId = existing.getCredentialId();
                        log.warn("Refresh token reuse detected for credentialId={} familyId={}",
                                credId, existing.getFamilyId());
                        return refreshTokenRepository.revokeFamily(existing.getFamilyId())
                                .then(Mono.<RefreshToken>error(new RefreshReuseDetected(credId)));
                    }
                    if (existing.getExpiresAt().isBefore(Instant.now())) {
                        return Mono.<RefreshToken>error(new InvalidCredentials("Refresh token expired"));
                    }
                    return Mono.just(existing);
                })
                .flatMap(existing -> credentialRepository.findById(existing.getCredentialId())
                        .switchIfEmpty(Mono.error(new InvalidCredentials("Account missing")))
                        .flatMap(cred -> rotateRefresh(existing, cred)));

        return tx.transactional(flow);
    }

    private Mono<TokenResponse> rotateRefresh(RefreshToken existing, Credential cred) {
        String newRaw = jwtService.generateRefreshToken();
        String newHash = jwtService.hashToken(newRaw);
        Instant now = Instant.now();
        Duration lifetime = jwtService.refreshTokenLifetime();

        existing.setRevoked(true);
        existing.setReplacedByHash(newHash);

        RefreshToken next = RefreshToken.builder()
                .tokenHash(newHash)
                .credentialId(cred.getId())
                .familyId(existing.getFamilyId())
                .expiresAt(now.plus(lifetime))
                .revoked(false)
                .createdAt(now)
                .build();

        String accessToken = jwtService.generateAccessToken(cred);

        return refreshTokenRepository.save(existing)
                .then(refreshTokenRepository.save(next))
                .thenReturn(TokenResponse.bearer(accessToken, newRaw, jwtService.accessTokenExpirySeconds()));
    }

    private Mono<TokenResponse> issueTokens(Credential c) {
        String accessToken = jwtService.generateAccessToken(c);
        String rawRefresh = jwtService.generateRefreshToken();
        String refreshHash = jwtService.hashToken(rawRefresh);
        Instant now = Instant.now();
        RefreshToken row = RefreshToken.builder()
                .tokenHash(refreshHash)
                .credentialId(c.getId())
                .familyId(UUID.randomUUID())
                .expiresAt(now.plus(jwtService.refreshTokenLifetime()))
                .revoked(false)
                .createdAt(now)
                .build();
        return refreshTokenRepository.save(row)
                .thenReturn(TokenResponse.bearer(accessToken, rawRefresh, jwtService.accessTokenExpirySeconds()));
    }
}
