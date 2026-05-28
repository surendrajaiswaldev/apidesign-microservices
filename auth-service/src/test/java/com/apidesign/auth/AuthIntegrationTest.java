package com.apidesign.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.apidesign.auth.dto.LoginRequest;
import com.apidesign.auth.dto.RefreshRequest;
import com.apidesign.auth.dto.RegisterRequest;
import com.apidesign.auth.dto.TokenResponse;
import com.apidesign.auth.entity.RefreshToken;
import com.apidesign.auth.repository.RefreshTokenRepository;
import com.apidesign.auth.security.JwtService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class AuthIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("auth_db");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry r) {
        String r2dbcUrl = postgres.getJdbcUrl().replace("jdbc:", "r2dbc:");
        r.add("spring.r2dbc.url", () -> r2dbcUrl);
        r.add("spring.r2dbc.username", postgres::getUsername);
        r.add("spring.r2dbc.password", postgres::getPassword);
        r.add("spring.flyway.url", postgres::getJdbcUrl);
        r.add("spring.flyway.user", postgres::getUsername);
        r.add("spring.flyway.password", postgres::getPassword);
    }

    @Autowired WebTestClient webTestClient;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired JwtService jwtService;

    @Test
    void register_thenLogin_thenRefresh_succeeds() {
        String email = uniqueEmail();
        TokenResponse registered = register(email, "password123").returnResult().getResponseBody();
        assertThat(registered).isNotNull();
        assertThat(registered.accessToken()).isNotBlank();
        assertThat(registered.refreshToken()).isNotBlank();
        assertThat(registered.tokenType()).isEqualTo("Bearer");

        TokenResponse logged = webTestClient.post().uri("/auth/login")
                .bodyValue(new LoginRequest(email, "password123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TokenResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(logged).isNotNull();
        assertThat(logged.refreshToken()).isNotBlank();

        TokenResponse refreshed = webTestClient.post().uri("/auth/refresh")
                .bodyValue(new RefreshRequest(logged.refreshToken()))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TokenResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(refreshed).isNotNull();
        assertThat(refreshed.refreshToken())
                .isNotBlank()
                .isNotEqualTo(logged.refreshToken());
        assertThat(refreshed.accessToken()).isNotBlank();
    }

    @Test
    void register_withDuplicateEmail_returns409() {
        String email = uniqueEmail();
        registerRaw(email, "password123").expectStatus().isCreated();
        webTestClient.post().uri("/auth/register")
                .bodyValue(new RegisterRequest(email, "password123"))
                .exchange()
                .expectStatus().isEqualTo(409);
    }

    @Test
    void login_withWrongPassword_returns401() {
        String email = uniqueEmail();
        registerRaw(email, "password123").expectStatus().isCreated();
        webTestClient.post().uri("/auth/login")
                .bodyValue(new LoginRequest(email, "wrongpass1"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void refresh_withRevokedToken_revokesFamilyAndReturns401() {
        String email = uniqueEmail();
        TokenResponse initial = register(email, "password123").returnResult().getResponseBody();
        assertThat(initial).isNotNull();

        TokenResponse rotated = webTestClient.post().uri("/auth/refresh")
                .bodyValue(new RefreshRequest(initial.refreshToken()))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TokenResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(rotated).isNotNull();

        // Reuse the original (now-revoked) refresh token: expect 401
        webTestClient.post().uri("/auth/refresh")
                .bodyValue(new RefreshRequest(initial.refreshToken()))
                .exchange()
                .expectStatus().isUnauthorized();

        // Find the family that the initial token belongs to and verify every row is revoked
        String initialHash = jwtService.hashToken(initial.refreshToken());
        RefreshToken initialRow = refreshTokenRepository.findByTokenHash(initialHash).block();
        assertThat(initialRow).isNotNull();
        UUID familyId = initialRow.getFamilyId();

        long unrevoked = refreshTokenRepository.findByFamilyId(familyId)
                .filter(rt -> !Boolean.TRUE.equals(rt.getRevoked()))
                .count()
                .block();
        assertThat(unrevoked).isEqualTo(0L);
    }

    private WebTestClient.ResponseSpec registerRaw(String email, String password) {
        return webTestClient.post().uri("/auth/register")
                .bodyValue(new RegisterRequest(email, password))
                .exchange();
    }

    private WebTestClient.BodySpec<TokenResponse, ?> register(String email, String password) {
        return registerRaw(email, password)
                .expectStatus().isCreated()
                .expectBody(TokenResponse.class);
    }

    private static String uniqueEmail() {
        return "u-" + UUID.randomUUID() + "@example.com";
    }
}
