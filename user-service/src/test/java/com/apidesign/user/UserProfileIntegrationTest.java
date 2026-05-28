package com.apidesign.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.apidesign.user.dto.UpdateProfileRequest;
import com.apidesign.user.dto.UserProfileResponse;
import com.apidesign.user.security.JwtService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class UserProfileIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("user_db");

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
    @Autowired JwtService jwtService;

    @Test
    void getMe_withoutToken_returns401() {
        webTestClient.get().uri("/users/me")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void putMe_createsProfileOnFirstCall() {
        long authUserId = 1001L;
        String token = mintToken(authUserId, "u1001@example.com");

        UserProfileResponse created = webTestClient.put().uri("/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(new UpdateProfileRequest("Alice", "Smith", "+1234567890",
                        "1 Main St", "Springfield", "USA"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(UserProfileResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(created).isNotNull();
        assertThat(created.authUserId()).isEqualTo(authUserId);
        assertThat(created.firstName()).isEqualTo("Alice");
        assertThat(created.city()).isEqualTo("Springfield");
        assertThat(created.id()).isNotNull();
    }

    @Test
    void putMe_updatesExistingProfile() {
        long authUserId = 1002L;
        String token = mintToken(authUserId, "u1002@example.com");

        webTestClient.put().uri("/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(new UpdateProfileRequest("Bob", "Initial", null, null, null, null))
                .exchange()
                .expectStatus().isOk();

        UserProfileResponse updated = webTestClient.put().uri("/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(new UpdateProfileRequest(null, "Updated", "+15550001",
                        null, "NewCity", null))
                .exchange()
                .expectStatus().isOk()
                .expectBody(UserProfileResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(updated).isNotNull();
        assertThat(updated.firstName()).isEqualTo("Bob");
        assertThat(updated.lastName()).isEqualTo("Updated");
        assertThat(updated.phone()).isEqualTo("+15550001");
        assertThat(updated.city()).isEqualTo("NewCity");
    }

    @Test
    void getMe_returnsProfileForCurrentUser() {
        long authUserId = 1003L;
        String token = mintToken(authUserId, "u1003@example.com");

        webTestClient.put().uri("/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(new UpdateProfileRequest("Carol", "Q", "+1", "addr", "city", "country"))
                .exchange()
                .expectStatus().isOk();

        UserProfileResponse me = webTestClient.get().uri("/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody(UserProfileResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(me).isNotNull();
        assertThat(me.authUserId()).isEqualTo(authUserId);
        assertThat(me.firstName()).isEqualTo("Carol");
    }

    private String mintToken(long authUserId, String email) {
        return jwtService.generateAccessTokenForTest(authUserId, email, List.of("USER"));
    }
}
