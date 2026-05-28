package com.apidesign.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.apidesign.product.dto.CreateProductRequest;
import com.apidesign.product.dto.PageResponse;
import com.apidesign.product.dto.ProductResponse;
import com.apidesign.product.dto.StockChangeRequest;
import com.apidesign.product.security.JwtService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ProductIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("product_db");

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
    @Autowired ObjectMapper objectMapper;

    @Test
    void list_isPublic() throws Exception {
        byte[] body = webTestClient.get().uri("/products?page=0&size=20")
                .exchange()
                .expectStatus().isOk()
                .expectBody().returnResult().getResponseBody();

        assertThat(body).isNotNull();
        PageResponse<ProductResponse> page = objectMapper.readValue(
                body, new TypeReference<PageResponse<ProductResponse>>() {});
        assertThat(page.content()).hasSize(5);
        assertThat(page.totalElements()).isEqualTo(5L);
        assertThat(page.content())
                .extracting(ProductResponse::sku)
                .contains("KBD-001", "MOU-001", "MON-001", "HUB-001", "STD-001");
    }

    @Test
    void decrementStock_atomicallyRejectsOverdraft() {
        String adminToken = jwtService.generateAccessTokenForTest(1L, "admin@example.com", List.of("ADMIN"));
        String userToken = jwtService.generateAccessTokenForTest(2L, "user@example.com", List.of("USER"));

        ProductResponse created = webTestClient.post().uri("/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CreateProductRequest(
                        "Test Widget", "tiny stock", "WGT-001",
                        new BigDecimal("9.99"), 2, "TEST"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(ProductResponse.class)
                .returnResult().getResponseBody();

        assertThat(created).isNotNull();
        assertThat(created.stockQuantity()).isEqualTo(2);

        webTestClient.post().uri("/products/{id}/decrement-stock", created.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new StockChangeRequest(3))
                .exchange()
                .expectStatus().isEqualTo(409);

        ProductResponse afterAttempt = webTestClient.get().uri("/products/{id}", created.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody(ProductResponse.class)
                .returnResult().getResponseBody();

        assertThat(afterAttempt).isNotNull();
        assertThat(afterAttempt.stockQuantity()).isEqualTo(2);
    }
}
